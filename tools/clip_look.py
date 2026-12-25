"""Unified real-coat film & still studio for 1 or N animals, offline (2026-12-22, unified 2026-12-25).

Draws the game's own GeckoLib models and textures on textured savanna ground with sun, hemisphere light, and soft
shadows — for judging how a move, coat, soft-bent spine, feeding stage, or close-up contact actually LOOKS.
Nothing is judged here; posed by the same rules as clip_check.py (tools/anim_lab.py, GeckoLib's blends, soft_joints.py).

CLI:
    python tools/clip_look.py sheet <what> [<what2> ...] [--times 0,0.3,0.6] [--views hero,side]
                                    [--out look.png] [--cell 480x360] [--cols N] [--plain] [--black]
                                    [--model <geo>] [--speed <px/s>] [--look <tex>] [--size <s>] [--hidden b1,b2]
                                    [--close <bone>] [--radius <px>] [--zoom <k>]
    python tools/clip_look.py video <what> [<what2> ...] [--slow 4] [--views hero,side]
                                    [--out look.mp4] [--size 1280x720] [--name <label>]
                                    [--sound <t:snd,...|auto>] [--ref <video> --cycle <s0,s1>]
    python tools/clip_look.py duet  <animal> <duet_name> [--out duet.mp4|duet.png] [--times ...] [--views hero,side]
                                    [--slow 3] [--looks tex_a,tex_b] [--close [bone|beats]] [--radius <px>]
                                    [--sound <t:snd,...|auto>] [--ref <video> --cycle <s0,s1>]
    python tools/clip_look.py close <what> [<what2> ...] --bone <bone> [--times 0,0.3,0.6]
                                    [--views side,other,under] [--out close.png] [--cell 480x360] [--radius <px>]
    python tools/clip_look.py close <animal> --duet <duet_name> [--bone <bone>|beats] [--views side,other,under]
    python tools/clip_look.py interactive <what> [<what2> ...] [--duet <animal>:<duet>]
                                    [--compare <what_b> | --compare-duet <animal>:<duet>]
                                    [--out review.html] [--fps 24] [--view hero] [--title <title>]

  <what>   <animal>:<clip>[+<clip>...]   clips chained & blended as the game does (<clip>*3 loops 3x; <clip>*0.5 half),
           or <model> alone for a static prop/carcass, or <path/to/file.bbmodel>[:<anim>] (read-only Blockbench load);
           append @x,z[,yaw] to place an actor on stage (px, deg + left).
  views    hero (3/4 front), side (left), other (right), front, back, rear (3/4 behind), above, low, under (looking
           up with ground hidden and soft underside fill light so paw pads, jaws, and cheeks are crystal clear).
  --close  tight centered close-up on <bone> or <actor>:<bone> (or 'beats' on a duet: each contact beat's bone pair).
  --sound  mix real mod .ogg sounds or procedural foley (step,thud,snap,whoosh,click,drum) onto exact timestamps,
           e.g. "0.35:spotted_hyena_bite,0.85:thud" or "auto" on a duet.
  --ref    place real wildlife footage side-by-side synced to the clip via --cycle <start_s,end_s>.
  --plain  no labels      --black  plain silhouette on light background

Python API:
    Actor, Still, BBModelActor, Soft, Prop, Stage, Look,
    of_clip, bbmodel_actor, duet_actors, duet, on_stage, sheet, video, interactive,
    stills, film, board, close_look, as_lab, clip_pose, VIEWS, CAMS, STAGE_CAMS.

Needs Edge or Chrome (as tools/viewer_shot.py) and, for video, ffmpeg.
"""
import base64
import io
import json
import math
import os
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402
import model_parts as mp  # noqa: E402
import motion_kit as mk  # noqa: E402
import viewer_shot  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'savanna/src/main/resources/assets/antcolonies'
BLEND = 0.2
REST = ((0, 0, 0), (0, 0, 0), (1, 1, 1))

# Named camera angles (yaw deg, pitch deg) in Three.js space (head faces -Z; -X is animal's left, +X is animal's right).
VIEWS = {
    'hero': (-38, 14),
    'three': (-38, 14),
    'three2': (38, 14),
    'side': (-90, 5),
    'other': (90, 5),
    'side2': (90, 5),
    'right': (90, 5),
    'front': (0, 8),
    'back': (180, 12),
    'rear': (-140, 16),
    'back2': (140, 16),
    'above': (-90, 62),
    'top': (-90, 62),
    'low': (-52, -1),
    'under': (0, -82),
}

# Direction-vector cameras (hunt_film convention: Three.js unit directions from target toward camera).
CAMS = {
    'side': (1, 0.12, 0),
    'side2': (-1, 0.12, 0),
    'three': (0.8, 0.45, -0.75),
    'three2': (-0.8, 0.45, -0.75),
    'front': (0, 0.15, -1),
    'back': (0.25, 0.3, 1),
    'back2': (-0.6, 0.4, 0.8),
    'top': (0.001, 1, 0.02),
    'under': (0, -1, -0.14),
}

# Fixed stage-px cameras (coat_film convention: stage px from scene middle, +x stage left, +y up, -z forward).
STAGE_CAMS = {
    'side':  {'from': (150, 26, 0),    'to': (0, 9, 0), 'fov': 20},
    'right': {'from': (-150, 26, 0),   'to': (0, 9, 0), 'fov': 20},
    'other': {'from': (-150, 26, 0),   'to': (0, 9, 0), 'fov': 20},
    'three': {'from': (88, 46, -92),   'to': (0, 8, 0), 'fov': 24},
    'hero':  {'from': (88, 46, -92),   'to': (0, 8, 0), 'fov': 24},
    'back':  {'from': (84, 56, 98),    'to': (0, 8, 0), 'fov': 24},
    'front': {'from': (18, 30, -140),  'to': (0, 9, 0), 'fov': 20},
    'above': {'from': (0.1, 170, 0),   'to': (0, 0, 0), 'fov': 20},
    'under': {'from': (0, -90, -14),   'to': (0, 8, 0), 'fov': 24, 'hideGround': True},
}

PAGE = r"""<!DOCTYPE html><meta charset="utf-8"><style>body{margin:0;background:#000}canvas{display:block}</style>
<canvas id="out"></canvas><script>%THREE%</script><script>
const D = %DATA%;
const FACES = ['east','west','up','down','south','north'];
function box(c, tw, th) {
  const g = new THREE.BoxGeometry(...c.size.map(v => Math.max(v, 0.02))), uv = g.attributes.uv;
  FACES.forEach((f, i) => { const face = c.uv && c.uv[f]; if (!face) return;
    const [u0, v0] = face.uv, [w, h] = face.uv_size;
    for (let j = i * 4; j < i * 4 + 4; j++) uv.setXY(j, (u0 + uv.getX(j) * w) / tw, 1 - (v0 + (1 - uv.getY(j)) * h) / th); });
  return g;
}
const rad = v => v * Math.PI / 180, turn = (o, r) => o.rotation.set(rad(-r[0]), rad(r[1]), rad(-r[2]), 'ZYX');
const gl = document.createElement('canvas');
const R = new THREE.WebGLRenderer({canvas: gl, antialias: true, preserveDrawingBuffer: true});
R.shadowMap.enabled = !D.black; R.shadowMap.type = THREE.PCFSoftShadowMap;
const S = new THREE.Scene(), SKY = new THREE.Color(D.bg || (D.black ? '#ffffff' : '#bcd3df'));
S.background = SKY;
if (!D.black) S.fog = new THREE.Fog(SKY, 26, 60);
const hemi = new THREE.HemisphereLight('#fff6e2', '#8a7650', 0.78); S.add(hemi);
const sun = new THREE.DirectionalLight('#fff1cf', 0.72); sun.castShadow = !D.black; sun.shadow.mapSize.set(2048, 2048);
sun.shadow.bias = -0.0006; Object.assign(sun.shadow.camera, {left: -6, right: 6, top: 6, bottom: -6, near: 0.5, far: 40});
S.add(sun); S.add(sun.target);
const underLight = new THREE.DirectionalLight('#fff6e8', 0.0); S.add(underLight); S.add(underLight.target);
const groundGroup = new THREE.Group(); S.add(groundGroup);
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
    const m = new THREE.Mesh(g, [b, b, a, b, b, b]); m.position.set((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2);
    m.receiveShadow = true; m.castShadow = true; groundGroup.add(m); };
  if (D.step) { const [z, h] = D.step.map(v => v / 16);
    slab(-40, 40, -3, 0, z, 60); slab(-40, 40, -3, h, -60, z); }
  else slab(-120, 120, -3, 0, -120, 120);
}
window.loaded = 0;
const actors = D.actors.map((a, ai) => {
  const img = new Image(); const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false;
  img.onload = () => { t.needsUpdate = true; window.loaded += 1; };
  img.src = a.texture;
  const bcol = a.blackColor || (D.actors.length > 1 && ai > 0 ? '#8c867a' : '#000000');
  const mat = D.black ? new THREE.MeshBasicMaterial({color: bcol, side: THREE.DoubleSide})
                      : new THREE.MeshLambertMaterial({map: t, alphaTest: 0.45, side: THREE.DoubleSide});
  if (a.kind === 'mesh') {
    const uv = [], ix = [];
    a.cubes.forEach((fs, c) => fs.forEach(q => [0, 1, 2, 0, 2, 3].forEach(i => { ix.push(c * 8 + q[i][0]); uv.push(q[i][1], 1 - q[i][2]); })));
    const g = new THREE.BufferGeometry(), P = new Float32Array(ix.length * 3);
    g.setAttribute('position', new THREE.BufferAttribute(P, 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
    const m = new THREE.Mesh(g, mat); m.castShadow = m.receiveShadow = !D.black; m.frustumCulled = false; S.add(m);
    const raw = a.at ? Uint8Array.from(atob(a.at), c => c.charCodeAt(0)) : new Uint8Array(0);
    return {kind: 'mesh', a, g, P, ix, v: new Float32Array(raw.buffer), stride: a.cubes.length * 24};
  }
  const root = new THREE.Group(), groups = {}; root.scale.set(-1 / 16, 1 / 16, 1 / 16); S.add(root);
  a.bones.forEach(b => {
    const g = new THREE.Group(); g.matrixAutoUpdate = false; groups[b.name] = g; root.add(g);
    (b.cubes || []).forEach(c => {
      const m = new THREE.Mesh(box(c, a.w, a.h), mat); m.castShadow = m.receiveShadow = !D.black;
      const mid = [0, 1, 2].map(i => c.origin[i] + c.size[i] / 2);
      if (c.rotation) {
        const h = new THREE.Group(), p = c.pivot || [0, 0, 0]; h.position.set(...p); turn(h, c.rotation);
        m.position.set(...mid.map((v, i) => v - p[i])); h.add(m); g.add(h);
      } else { m.position.set(...mid); g.add(m); }
    });
  });
  return {kind: 'rig', a, groups};
});
const VIEWS = %VIEWS%;
const cam = new THREE.PerspectiveCamera(26, 1, 0.01, 200);
const out = document.getElementById('out'), ctx = out.getContext('2d');
function poseFrame(i) {
  const f = D.frames[i];
  actors.forEach((k, n) => {
    if (k.kind === 'mesh') {
      const o = i * k.stride;
      for (let p = 0; p < k.ix.length; p++) {
        const off = o + k.ix[p] * 3;
        k.P[p * 3] = -k.v[off] / 16; k.P[p * 3 + 1] = k.v[off + 1] / 16; k.P[p * 3 + 2] = k.v[off + 2] / 16;
      }
      k.g.attributes.position.needsUpdate = true; k.g.computeVertexNormals();
    } else {
      const names = k.a.bones, rows = f.m[n];
      rows.forEach((m, j) => {
        const g = k.groups[names[j].name];
        if (!m) { g.visible = false; return; }
        g.visible = true;
        g.matrix.set(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], 0, 0, 0, 1);
        g.matrixWorldNeedsUpdate = true;
      });
    }
  });
}
function applyCam(spec, frameAt, w, h) {
  let at, pos, fov = 26, span = 3.0, isUnder = false, hideGround = false;
  if (typeof spec === 'string') {
    const [yaw, pitch] = VIEWS[spec] || VIEWS.hero, fit = D.fit;
    at = new THREE.Vector3(fit.x + frameAt[0], fit.y, fit.z + frameAt[1]);
    const half = Math.tan(rad(fov / 2));
    const far = Math.max(fit.h / 2 / half, fit.r / (half * w / h)) * 1.0 + fit.r * 0.3;
    const a = rad(yaw), p = rad(pitch);
    isUnder = (spec === 'under' || pitch < -25);
    const py = isUnder ? (at.y + Math.sin(p) * far) : Math.max(0.12, at.y + Math.sin(p) * far);
    pos = new THREE.Vector3(at.x + Math.sin(a) * Math.cos(p) * far, py, at.z - Math.cos(a) * Math.cos(p) * far);
    span = Math.max(fit.r, fit.h / 2);
    hideGround = isUnder;
  } else if (spec.from && spec.to) {
    fov = spec.fov || 24;
    pos = new THREE.Vector3(-spec.from[0] / 16, spec.from[1] / 16, spec.from[2] / 16);
    at = new THREE.Vector3(-spec.to[0] / 16, spec.to[1] / 16, spec.to[2] / 16);
    isUnder = !!spec.hideGround || pos.y < 0.02;
    hideGround = isUnder;
    span = Math.max(2.0, pos.distanceTo(at) * 0.45);
  } else if (spec.dir) {
    fov = spec.fov || 22;
    const t = spec.target || [0, 0, 0];
    at = new THREE.Vector3(-t[0] / 16, t[1] / 16, t[2] / 16);
    const d = new THREE.Vector3(...spec.dir).normalize();
    const r = (spec.radius || 16) / 16;
    const far = r / Math.tan(rad(fov / 2));
    pos = at.clone().addScaledVector(d, far);
    isUnder = !!spec.hideGround || d.y < -0.5 || pos.y < 0.02;
    hideGround = isUnder;
    span = r;
  } else {
    fov = spec.fov || 26;
    const vname = spec.view || 'side', base = VIEWS[vname] || VIEWS.side;
    const yaw = base[0] + (spec.yawOffset || 0), pitch = (spec.pitch != null ? spec.pitch : base[1]);
    const t = spec.target || [0, 0, 0];
    at = new THREE.Vector3(-t[0] / 16, t[1] / 16, t[2] / 16);
    const r = (spec.radius || 6) / 16, half = Math.tan(rad(fov / 2));
    const far = Math.max(r / half, r / (half * (w / h))) * 1.12;
    const a = rad(yaw), p = rad(pitch);
    isUnder = !!spec.hideGround || vname === 'under' || pitch < -25;
    const py = isUnder ? (at.y + Math.sin(p) * far) : Math.max(0.05, at.y + Math.sin(p) * far);
    pos = new THREE.Vector3(at.x + Math.sin(a) * Math.cos(p) * far, py, at.z - Math.cos(a) * Math.cos(p) * far);
    hideGround = isUnder || pos.y < 0.02;
    span = r;
  }
  const dist = Math.max(0.05, pos.distanceTo(at));
  cam.fov = fov; cam.aspect = w / h;
  cam.near = Math.max(0.005, dist * 0.04); cam.far = Math.max(200, dist * 16);
  cam.position.copy(pos); cam.lookAt(at); cam.updateProjectionMatrix();
  if (S.fog) { S.fog.near = Math.max(26, dist * 2.8); S.fog.far = Math.max(60, dist * 6.5); }
  groundGroup.visible = !D.black && !hideGround;
  const sc = Math.max(2.2, Math.min(22, span * 2.4));
  sun.position.set(at.x - Math.max(3.5, sc * 0.8), at.y + Math.max(7, sc * 1.8), at.z - Math.max(4, sc * 0.9));
  sun.target.position.copy(at); sun.target.updateMatrixWorld();
  Object.assign(sun.shadow.camera, {left: -sc, right: sc, top: sc, bottom: -sc, near: 0.2, far: Math.max(40, sc * 8)});
  sun.shadow.camera.updateProjectionMatrix();
  underLight.intensity = (!D.black && isUnder) ? 0.52 : 0.0;
  if (isUnder) { underLight.position.set(at.x, at.y - Math.max(4, sc), at.z - 0.5); underLight.target.position.copy(at); underLight.target.updateMatrixWorld(); }
}
function draw(i, view, x, y, w, h, label) {
  poseFrame(i);
  const f = D.frames[i];
  applyCam(view, f.at || [0, 0], w, h);
  if (gl.width !== w || gl.height !== h) R.setSize(w, h, false);
  R.render(S, cam); ctx.drawImage(gl, x, y, w, h);
  if (label) {
    ctx.font = '600 15px Segoe UI, sans-serif'; ctx.fillStyle = 'rgba(20,16,10,.68)';
    const tw = ctx.measureText(label).width;
    ctx.fillRect(x, y, tw + 16, 24); ctx.fillStyle = '#fff'; ctx.fillText(label, x + 8, y + 17);
  }
}
function sheet(cells, w, h, kind) {
  out.width = w; out.height = h; ctx.fillStyle = D.bg || '#fff'; ctx.fillRect(0, 0, w, h);
  cells.forEach(c => draw(...c)); return out.toDataURL(kind || 'image/png', 0.93);
}
window.shotLive = (mats, cams, w, h, kind) => {
  actors.forEach((k, n) => {
    if (k.kind !== 'rig' || !mats[n]) return;
    const names = k.a.bones;
    mats[n].forEach((m, j) => {
      const g = k.groups[names[j].name];
      if (!m) { g.visible = false; return; }
      g.visible = true;
      g.matrix.set(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], 0, 0, 0, 1);
      g.matrixWorldNeedsUpdate = true;
    });
  });
  if (gl.width !== w || gl.height !== h) R.setSize(w, h, false);
  return cams.map(c => { applyCam(c, [0, 0], w, h); R.render(S, cam); return gl.toDataURL(kind || 'image/jpeg', 0.93).split(',', 2)[1]; });
};
</script>"""


# --- shared helpers -----------------------------------------------------------------------------------------------------
def full_name(animal, clip):
    if clip in animal.data:
        return clip
    hits = [k for k in animal.data if k.endswith('.' + clip)]
    if not hits:
        raise SystemExit(f'{animal.name} has no clip {clip}')
    return hits[0]


def as_lab(pose):
    """A maker's pose ({bone: {rotation, position, scale}}) as anim_lab's ({bone: (rotation, position, scale)})."""
    return {b: v if isinstance(v, tuple) else (tuple(v.get('rotation', (0, 0, 0))),
                                               tuple(v.get('position', (0, 0, 0))),
                                               tuple(v.get('scale', (1, 1, 1))))
            for b, v in pose.items()}


def clip_pose(clip, t):
    """A clip dict's pose at t (GeckoLib's keys, straight between them), held at end or looped."""
    length = float(clip.get('animation_length', 1.0))
    return lab.Clip('x', clip).pose(t % length if clip.get('loop') is True else min(t, length))


def on_stage(boxes, x, z, yaw, size=1.0):
    """Place model-local posed boxes onto the shared stage frame (px, +x stage left, -z forward, yaw + left)."""
    return [(b, [mk.stage_to_world((x, z), yaw, p, size) for p in cs], c) for b, cs, c in boxes]


def _resolve_texture(name, fallback=None):
    cand = name or fallback
    p = Path(cand)
    if p.exists():
        return p
    path = Path(lab.model_file(cand, 'textures', 'entity', f'{cand}.png'))
    if path.exists():
        return path
    hits = list(path.parent.glob(f'*/{cand}.png'))
    if hits:
        return hits[0]
    if fallback and fallback != cand:
        return _resolve_texture(fallback)
    raise FileNotFoundError(f'No texture found for {cand!r} (checked {path})')


def _load_geo(name):
    return json.load(open(lab.model_file(name, 'geo', 'entity', f'{name}.geo.json'), encoding='utf-8'))['minecraft:geometry'][0]


def _prepare_cubes(raw_bones):
    """Convert raw geo bones to viewer-ready cubes (handles inflate, legacy box-UV, and GeckoLib game_faces)."""
    norm = []
    for b in raw_bones:
        nb = dict(b)
        cubes = []
        for c in b.get('cubes', []):
            nc = dict(c)
            inf = float(nc.get('inflate', 0) or 0)
            if inf:
                nc['origin'] = [v - inf for v in nc['origin']]
                nc['size'] = [v + 2 * inf for v in nc['size']]
            uv = nc.get('uv')
            if not isinstance(uv, dict):
                nc['uv'] = {f: {'uv': [r[0], r[1]], 'uv_size': [r[2], r[3]]}
                            for f, r in lab.box_uv_faces(uv or [0, 0], c['size']).items()}
            cubes.append(nc)
        nb['cubes'] = cubes
        norm.append(nb)
    return {b['name']: b for b in mp.game_faces(norm)}


def _shape(model, look):
    """Mesh-actor face table (corner indices + UVs) and base64 texture, mirrored back to viewer paint layout."""
    g = _load_geo(model)
    tw, th = g['description']['texture_width'], g['description']['texture_height']
    by = _prepare_cubes(g['bones'])
    out = []
    for raw_b in g['bones']:
        b = by[raw_b['name']]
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
    tex = _resolve_texture(look, model)
    return {'cubes': out, 'texture': 'data:image/png;base64,' + base64.b64encode(tex.read_bytes()).decode()}


# --- actors -------------------------------------------------------------------------------------------------------------
class Actor:
    """One animal or prop on stage. Supports three creation styles:
      1. Clip chain (clip_look):   Actor('gemsbok', [('walk', 1.0), ('trot', 2.0)], model=..., speed=..., place=(x,z,yaw))
      2. Callback boxes (hunt_film): Actor('spotted_hyena', boxes_at_fn, look=...)
      3. Static / Stage-posed (coat_film): Actor('remains_impala_meaty', size=1.0, at=(0,-20), yaw=90, hidden=[...])
    """

    def __init__(self, animal, plays=None, model=None, speed=None, place=(0.0, 0.0, 0.0), *,
                 look=None, texture=None, size=None, at=None, yaw=None, lift=0.0, hidden=(), label=None,
                 yaw_right=False, _bone_fn=None, _yaw_fn=None):
        self.hidden = set(hidden)
        self.lift = float(lift)
        self.yaw_right = bool(yaw_right)
        self._bone_fn = _bone_fn
        self._yaw_fn = _yaw_fn
        self.scene = None
        self.plays = None

        if callable(plays):
            # Mode 2: hunt_film callback actor — Actor(model_name, boxes_at, look)
            model_name = animal.model_name if isinstance(animal, cc.Animal) else str(animal)
            self.kind = 'mesh'
            self.name = model_name
            self.model = model_name
            self.model_name = model_name
            self.animal = animal if isinstance(animal, cc.Animal) else None
            self.boxes_at = plays
            self.look = look or texture or (model if isinstance(model, str) else None) or model_name
            self.label = label or model_name
            self.size = float(size) if size is not None else 1.0
            self._place = (float(at[0]) if at is not None else float(place[0]),
                           float(at[1]) if at is not None else float(place[1]),
                           float(yaw) if yaw is not None else float(place[2]))
            self.at = (self._place[0], self._place[1])
            self.yaw = self._place[2]
            self.length = 0.0
            return

        if plays is None:
            # Mode 3: static / Stage-posed geo actor (no body plan required, e.g. carcass prop)
            geo_name = model or (animal.model_name if isinstance(animal, cc.Animal) else str(animal))
            self.kind = 'rig'
            self.name = animal.name if isinstance(animal, cc.Animal) else str(animal)
            self.model_name = geo_name
            self.animal = animal if isinstance(animal, cc.Animal) else None
            self.label = label or self.name
            self.size = float(size) if size is not None else (animal.size if isinstance(animal, cc.Animal) else 1.0)
            px = float(at[0]) if at is not None else float(place[0])
            pz = float(at[1]) if at is not None else float(place[1])
            pyaw = float(yaw) if yaw is not None else float(place[2])
            self.at = (px, pz)
            self.yaw = pyaw
            self._place = (px, pz, pyaw)
            geo = _load_geo(geo_name)
            self.bones = geo['bones']
            self.tw, self.th = geo['description']['texture_width'], geo['description']['texture_height']
            self.look = look or texture or geo_name
            self.texture = _resolve_texture(self.look, geo_name)
            self.model = lab.Model(geo_name, bones=self.bones)
            self.length = 0.0
            return

        # Mode 1: clip-chain actor (classic clip_look)
        self.kind = 'rig'
        self.animal = cc.Animal(animal, model=model) if isinstance(animal, str) else animal
        self.name = self.animal.name
        self.model_name = self.animal.model.name
        self.model = self.animal.model
        self.label = label or self.name
        self.size = float(size) if size is not None else self.animal.size
        px = float(at[0]) if at is not None else float(place[0])
        pz = float(at[1]) if at is not None else float(place[1])
        pyaw = float(yaw) if yaw is not None else float(place[2])
        self.at = (px, pz)
        self.yaw = pyaw
        self._place = (px, pz, pyaw)
        self.look = look or texture or self.model_name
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
        if not self.plays:
            return {}, 0.0, 0.0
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

    @property
    def place(self):
        return self._place

    @place.setter
    def place(self, val):
        self._place = tuple(float(v) for v in val)
        self.at = (self._place[0], self._place[1])
        self.yaw = self._place[2]

    def _yaw_left(self):
        return -self.yaw if self.yaw_right else self.yaw

    def to_stage(self, p, along=0.0, up=0.0):
        """Transform a model-local point (px) to stage space (px, +x left, +y up, -z forward)."""
        a = math.radians(self._yaw_left())
        c, s = math.cos(a), math.sin(a)
        x0, z0 = self.at
        x, y, z = p[0] * self.size, p[1] * self.size + up + self.lift, p[2] * self.size + along
        return (x0 + x * c - z * s, y, z0 + x * s + z * c)

    def world(self, bone, point, pose):
        """Where a point of a bone is on the stage in this pose (stage px)."""
        m = self.animal.model if self.animal is not None else self.model
        bname = self._resolve_bone(bone)
        return self.to_stage(m.world(bname, tuple(point), as_lab(pose)))

    def _hidden_set(self, hidden=None):
        return self.hidden if hidden is None else set(hidden)

    def _is_hidden(self, m, bname, hidden):
        if not hidden:
            return False
        to_bone = m.plan.to_bone if getattr(m, 'plan', None) else {}
        return any(n in hidden or to_bone.get(n, n) in hidden for n in m.chain(bname))

    def matrices_for_pose(self, pose, along=0.0, up=0.0, hidden=None):
        """Per-bone 3x4 row-major stage-px matrices (or None if hidden) for an explicit pose dict."""
        m = self.animal.model if self.animal is not None else self.model
        pose = as_lab(pose)
        hid = self._hidden_set(hidden)
        xf = m.transforms(pose)
        out = []
        for b in m.bones:
            if self._is_hidden(m, b['name'], hid):
                out.append(None)
                continue
            o = self.to_stage(m.world(b['name'], (0, 0, 0), pose, xf), along, up)
            axes = [self.to_stage(m.world(b['name'], e, pose, xf), along, up) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
            row = []
            for i in range(3):
                row += [round(a[i] - o[i], 5) for a in axes] + [round(o[i], 4)]
            out.append(row)
        return out

    def matrices(self, t_or_pose, hidden=None):
        """At timestamp t (float): returns (matrices, (travel_x, travel_z), up).
        For an explicit pose dict (Stage / coat_film): returns matrices list directly."""
        if isinstance(t_or_pose, dict):
            return self.matrices_for_pose(t_or_pose, hidden=hidden)
        t = float(t_or_pose)
        pose, along, up = self.pose(min(t, self.length) if self.plays else t)
        rows = self.matrices_for_pose(pose, along, up, hidden=hidden)
        a = math.radians(self._yaw_left())
        x0, z0 = self.at
        return rows, (x0 - along * math.sin(a), z0 + along * math.cos(a)), up

    def boxes_at(self, t):
        """Posed boxes [(geo_bone_name, [8 stage-px corners], col)] at time t — lets Soft wrap any Actor."""
        if self.kind == 'mesh':
            raise NotImplementedError('mesh actor must provide boxes_at')
        m = self.animal.model if self.animal is not None else self.model
        pose, along, up = self.pose(min(t, self.length) if self.plays else t)
        to_bone = m.plan.to_bone if getattr(m, 'plan', None) else {}
        hid = self.hidden
        out = []
        for bn, cs, col in m.posed(pose):
            if self._is_hidden(m, bn, hid):
                continue
            out.append((to_bone.get(bn, bn), [list(self.to_stage(p, along, up)) for p in cs], col))
        return out

    def _resolve_bone(self, bone):
        """Resolve a geo bone name or body-plan role name to the model's internal bone name (or None)."""
        if self.kind == 'mesh':
            if not hasattr(self, '_geo_bones'):
                try:
                    self._geo_bones = {b['name']: b for b in _load_geo(self.model_name)['bones']}
                except FileNotFoundError:
                    self._geo_bones = {}
            if bone in self._geo_bones:
                return bone
            return None
        m = self.animal.model if self.animal is not None else self.model
        if bone in m.by:
            return bone
        plan = getattr(m, 'plan', None)
        if plan:
            if bone in plan.to_role and plan.to_role[bone] in m.by:
                return plan.to_role[bone]
            if bone in plan.to_bone and plan.to_bone[bone] in m.by:
                return plan.to_bone[bone]
        return None

    def has_bone(self, bone):
        return self._resolve_bone(bone) is not None

    def bone_frame(self, bone, t, pose_override=None):
        """Return (center_px, radius_px, actor_yaw_left_deg) for bone at time t in stage space (px)."""
        if self._bone_fn is not None:
            return self._bone_fn(bone, t)
        if self.kind == 'mesh':
            boxes = self.boxes_at(t)
            pts = [p for bn, cs, _ in boxes if bn == bone for p in cs]
            if not pts:
                raise KeyError(f'Actor {self.label!r} has no posed boxes for bone {bone!r} at t={t}')
            lo = [min(p[i] for p in pts) for i in range(3)]
            hi = [max(p[i] for p in pts) for i in range(3)]
            center = [(lo[i] + hi[i]) * 0.5 for i in range(3)]
            own_r = max((hi[i] - lo[i]) * 0.5 for i in range(3))
            radius = max(4.5 * self.size, min(15.0 * self.size, max(own_r * 1.65, 5.5 * self.size)))
            yaw_deg = self._yaw_fn(t) if self._yaw_fn else self._yaw_left()
            return center, radius, yaw_deg
        m = self.animal.model if self.animal is not None else self.model
        bname = self._resolve_bone(bone)
        if bname is None:
            raise KeyError(f'Actor {self.label!r} has no bone {bone!r}')
        if pose_override is not None:
            pose, along, up = as_lab(pose_override), 0.0, 0.0
        else:
            pose, along, up = self.pose(min(t, self.length) if self.plays else t)
        xf = m.transforms(pose)
        pts = []
        for cb, corners, _ in m.cubes:
            if cb == bname:
                pts.extend(self.to_stage(m.world(bname, p, pose, xf), along, up) for p in corners)
        if pts:
            lo = [min(p[i] for p in pts) for i in range(3)]
            hi = [max(p[i] for p in pts) for i in range(3)]
            center = [(lo[i] + hi[i]) * 0.5 for i in range(3)]
            own_r = max((hi[i] - lo[i]) * 0.5 for i in range(3))
            radius = max(4.5 * self.size, min(15.0 * self.size, max(own_r * 1.65, 5.5 * self.size)))
        else:
            # Empty marker bone (e.g., carry): track its exact posed world pivot!
            piv = tuple(m.by[bname].get('pivot', (0.0, 0.0, 0.0)))
            center = list(self.to_stage(m.world(bname, piv, pose, xf), along, up))
            radius = 6.0 * self.size
        return center, radius, self._yaw_left()

    def shape(self):
        return _shape(self.model_name, self.look)

    def data(self):
        if self.kind == 'mesh':
            return {'kind': 'mesh', **self.shape()}
        m = self.animal.model if self.animal is not None else self.model
        geo = _load_geo(self.model_name)
        path = _resolve_texture(self.look, self.model_name)
        by = _prepare_cubes(geo['bones'])
        names = m.plan.to_bone if getattr(m, 'plan', None) else {}
        bones = [{'name': b['name'], 'cubes': by[names.get(b['name'], b['name'])].get('cubes', [])} for b in m.bones]
        return {
            'kind': 'rig',
            'label': self.label,
            'bones': bones,
            'w': geo['description']['texture_width'],
            'h': geo['description']['texture_height'],
            'texture': 'data:image/png;base64,' + base64.b64encode(path.read_bytes()).decode(),
        }


class BBModelActor(Actor):
    """Read-only Blockbench .bbmodel actor (embedded texture + optional embedded animation), never modifies the file."""

    def __init__(self, path, clip_name=None, *, texture=None, size=1.0, place=(0.0, 0.0, 0.0),
                 lift=0.0, hidden=(), label=None):
        import bbmodel_io
        bb = bbmodel_io.load_bbmodel(path, texture=texture)
        self._bb = bb
        self.kind = 'rig'
        self.animal = None
        self.name = bb['name']
        self.model_name = bb['name']
        self.model = lab.Model(bb['name'], bones=bb['bones'])
        self.label = label or bb['name']
        self.size = float(size)
        self._place = tuple(float(v) for v in place)
        self.at = (self._place[0], self._place[1])
        self.yaw = self._place[2]
        self.lift = float(lift)
        self.yaw_right = False
        self.hidden = set(bb.get('hidden', ())) | set(hidden)
        self.look = bb['name']
        self.scene = None
        self._bone_fn = None
        self._yaw_fn = None
        anims = bb.get('animations') or {}
        self._bb_clip = None
        if clip_name:
            if clip_name == '*' and anims:
                clip_name = next(iter(anims))
            if clip_name not in anims:
                avail = ', '.join(sorted(anims)) or '(none)'
                raise SystemExit(f'.bbmodel {path} has no animation {clip_name!r} (available: {avail})')
            self._bb_clip = lab.Clip(clip_name, anims[clip_name])
        self.plays = bool(self._bb_clip)
        self.length = self._bb_clip.length if self._bb_clip else 0.0

    def pose(self, t):
        if self._bb_clip is None:
            return {}, 0.0, 0.0
        u = (t % self._bb_clip.length) if self._bb_clip.loop else min(t, self._bb_clip.length)
        return self._bb_clip.pose(u), 0.0, 0.0

    def data(self):
        by = _prepare_cubes(self._bb['bones'])
        bones = [{'name': b['name'], 'cubes': by[b['name']].get('cubes', [])} for b in self.model.bones]
        return {
            'kind': 'rig',
            'label': self.label,
            'bones': bones,
            'w': self._bb['tw'],
            'h': self._bb['th'],
            'texture': self._bb['png_data_uri'],
        }


def bbmodel_actor(path, clip_name=None, *, texture=None, size=1.0, place=(0.0, 0.0, 0.0),
                  lift=0.0, hidden=(), label=None):
    """Load any Blockbench .bbmodel read-only as a clip_look Actor."""
    return BBModelActor(path, clip_name=clip_name, texture=texture, size=size, place=place,
                        lift=lift, hidden=hidden, label=label)


class Still(Actor):
    """Poses not in a file yet ({bone: {'rotation', 'position'}}, a clip's own form), one per whole second."""

    def __init__(self, animal, poses, model=None, place=(0.0, 0.0, 0.0), along=None, *,
                 look=None, texture=None, size=None, lift=0.0, hidden=(), label=None):
        self.kind = 'rig'
        self.animal = cc.Animal(animal, model=model) if isinstance(animal, str) else animal
        self.name = self.animal.name
        self.model_name = self.animal.model.name
        self.model = self.animal.model
        self.label = label or self.name
        self.size = float(size) if size is not None else self.animal.size
        self._place = tuple(float(v) for v in place)
        self.at = (self._place[0], self._place[1])
        self.yaw = self._place[2]
        self.lift = float(lift)
        self.yaw_right = False
        self.hidden = set(hidden)
        self.look = look or texture or self.model_name
        self.scene = None
        self.plays = True
        self._bone_fn = None
        self._yaw_fn = None
        self.length = max(0.0, len(poses) - 1.0)
        self.along = along or [0.0] * len(poses)
        self.poses = [as_lab(p) for p in poses]

    def pose(self, t):
        idx = max(0, min(len(self.poses) - 1, round(t)))
        return self.poses[idx], self.along[idx], 0.0


# --- soft-joint deformation (from hunt_film.py + soft_joints.py) --------------------------------------------------------
class Soft(Actor):
    """An actor whose back bends smoothly at soft joints (tools/soft_joints.py): joints {bone: blend_px},
    ride {bone: host_back_bone} for a mane/crest that bends with the back underneath. Wraps any Actor."""

    def __init__(self, actor, joints, ride=None):
        import soft_joints as sj
        self._actor = actor
        model_name = actor.model_name if hasattr(actor, 'model_name') else actor.model
        super().__init__(model_name, self._boxes, look=getattr(actor, 'look', model_name),
                         size=getattr(actor, 'size', 1.0), label=getattr(actor, 'label', model_name))
        self.plain = actor.boxes_at
        self.ride = ride or {}
        self.length = getattr(actor, 'length', 0.0)
        self.scene = getattr(actor, 'scene', None)
        g = _load_geo(model_name)
        self.bones = g['bones']
        self.soft = sj.SoftBody(self.bones, joints)
        self.rest, self.cuts = [], []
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
        if host:
            w = self.soft.riding(host, at([.5, 0, .5]))
            return [[(at([k >> 2 & 1, k >> 1 & 1, k & 1]), w) for k in range(8)]]
        n = max(1, math.ceil(long / 0.4))
        w = lambda p: self.soft.weights(bone, p)
        rows = [[(p, w(p)) for p in (at([k >> 2 & 1, k >> 1 & 1, (i + (k & 1)) / n]) for k in range(8))] for i in range(n)]
        return None if all(len(q) == 1 and q[0][0] == bone for r in rows for _, q in r) else rows

    def _boxes(self, t):
        posed, out, frames = self.plain(t), [], {}
        for (b, cs, _), rest in zip(posed, self.rest):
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

    def bone_frame(self, bone, t, pose_override=None):
        try:
            return super().bone_frame(bone, t, pose_override)
        except KeyError:
            return self._actor.bone_frame(bone, t, pose_override)

    def shape(self):
        whole = _shape(self.model_name, self.look)
        cubes = []
        for faces, cut in zip(whole['cubes'], self.cuts):
            if cut is None:
                cubes.append(faces)
                continue
            n = len(cut)
            for i in range(n):
                part = []
                for f in faces:
                    ends = {q[0] & 1 for q in f}
                    if len(ends) == 1:
                        if (i == 0 and ends == {0}) or (i == n - 1 and ends == {1}):
                            part.append(f)
                        continue
                    lo = {q[0] & 6: q for q in f if not q[0] & 1}
                    hi = {q[0] & 6: q for q in f if q[0] & 1}
                    part.append([[q[0]] + [lo[q[0] & 6][m] + (hi[q[0] & 6][m] - lo[q[0] & 6][m]) * (i + (q[0] & 1)) / n for m in (1, 2)] for q in f])
                cubes.append(part)
        return {'cubes': cubes, 'texture': whole['texture']}


class _Bend:
    """A joint's own turn and shift taken part way: the child against the parent, both from rest."""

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
    return [[(e * i - f * h) / k, (c * h - b * i) / k, (b * f - c * e) / k],
            [(f * g - d * i) / k, (a * i - c * g) / k, (c * d - a * f) / k],
            [(d * h - e * g) / k, (b * g - a * h) / k, (a * e - b * d) / k]]


def _go(frame, p):
    m, t = frame
    return [sum(m[i][j] * p[j] for j in range(3)) + t[i] for i in range(3)]


def _back(a, b):
    inv = _inv(a[0])
    return _mul(inv, b[0]), [sum(inv[i][j] * (b[1][j] - a[1][j]) for j in range(3)) for i in range(3)]


class Prop(Actor):
    """Plain coloured boxes beside the animals (stick, grass tuft): corners_at(t) -> [8 corners per box], colour (r,g,b)."""

    def __init__(self, corners_at, colour, size=1.0, label='prop'):
        self.kind = 'mesh'
        self.name = label
        self.model = label
        self.model_name = label
        self.look = label
        self.label = label
        self.animal = None
        self.corners_at, self.colour, self.size = corners_at, colour, float(size)
        self.count = len(corners_at(0.0))
        self.length = 0.0
        self.scene = None
        self.hidden = set()
        self._place = (0.0, 0.0, 0.0)
        self.at = (0.0, 0.0)
        self.yaw = 0.0
        self.lift = 0.0
        self.yaw_right = False
        self._bone_fn = None
        self._yaw_fn = None

    def boxes_at(self, t):
        return on_stage([('prop', cs, None) for cs in self.corners_at(t)], 0.0, 0.0, 0.0, self.size)

    def shape(self):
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
        return {'cubes': [faces] * self.count, 'texture': 'data:image/png;base64,' + base64.b64encode(f.getvalue()).decode()}


# --- clip & duet constructors -------------------------------------------------------------------------------------------
def of_clip(animal, clip, path=lambda t: (0.0, 0.0, 0.0), look=None, size=1.0, start=0.0, model=None, hidden=()):
    """A clip from the game's files moved along path(t) -> (x, z, yaw_left_deg) on stage (px)."""
    a = cc.Animal(animal, model=model) if isinstance(animal, str) else animal
    cname = full_name(a, clip)
    pl = cc.Played(a, cname)
    loop = a.data[cname].get('loop') is True
    hid = set(hidden)
    to_bone = a.model.plan.to_bone if getattr(a.model, 'plan', None) else {}

    def _at(t):
        u = t + start
        return u % pl.length if loop else min(u, pl.length)

    def boxes_at(t):
        x, z, yaw = path(t)
        posed = a.model.posed(pl.pose(_at(t)))
        if hid:
            posed = [(bn, cs, c) for bn, cs, c in posed
                     if not any(n in hid or to_bone.get(n, n) in hid for n in a.model.chain(bn))]
        return on_stage([(to_bone.get(bn, bn), cs, c) for bn, cs, c in posed], x, z, yaw, size)

    def bone_fn(bone, t):
        x, z, yaw = path(t)
        pose = pl.pose(_at(t))
        bname = bone if bone in a.model.by else (a.model.plan.to_role.get(bone) if getattr(a.model, 'plan', None) else None)
        if bname is None or bname not in a.model.by:
            raise KeyError(f'{a.name} has no bone {bone!r}')
        xf = a.model.transforms(pose)
        pts = [mk.stage_to_world((x, z), yaw, a.model.world(bname, p, pose, xf), size)
               for cb, corners, _ in a.model.cubes if cb == bname for p in corners]
        if pts:
            lo = [min(p[i] for p in pts) for i in range(3)]
            hi = [max(p[i] for p in pts) for i in range(3)]
            center = [(lo[i] + hi[i]) * 0.5 for i in range(3)]
            own_r = max((hi[i] - lo[i]) * 0.5 for i in range(3))
            radius = max(4.5 * size, min(15.0 * size, max(own_r * 1.65, 5.5 * size)))
        else:
            piv = tuple(a.model.by[bname].get('pivot', (0.0, 0.0, 0.0)))
            center = mk.stage_to_world((x, z), yaw, a.model.world(bname, piv, pose, xf), size)
            radius = 6.0 * size
        return center, radius, yaw

    act = Actor(a.model_name, boxes_at, look=look, size=size, label=a.name,
                _bone_fn=bone_fn, _yaw_fn=lambda t: path(t)[2])
    act.animal = a
    act.length = pl.length
    return act


def duet_actors(animal, name, looks=(None, None), hidden=((), ())):
    """Build (duet_obj, [actor_a, actor_b]) from a body plan's duets section, with exact bone tracking."""
    a = cc.Animal(animal) if isinstance(animal, str) else animal
    duets = a.plan_data.get('duets', {})
    if name not in duets:
        avail = [k for k in duets if k != 'about']
        raise SystemExit(f'{a.name} has no duet {name!r} (available: {", ".join(avail) or "none"})')
    d = cc.Duet(a, name, duets[name])

    def _make(role, look, hid_bones):
        an = d.a if role == 'a' else d.b
        sz = d.sa if role == 'a' else d.sb
        keys = d.keys_a if role == 'a' else d.keys_b
        hid = set(hid_bones)
        to_bone = an.model.plan.to_bone if getattr(an.model, 'plan', None) else {}

        def boxes_at(t):
            bt = min(t, d.length)
            boxes, _, _ = d.posed(role, bt)
            if hid:
                boxes = [(bn, cs, c) for bn, cs, c in boxes
                         if not any(n in hid or to_bone.get(n, n) in hid for n in an.model.chain(bn))]
            return [(to_bone.get(bn, bn), cs, c) for bn, cs, c in boxes]

        def bone_fn(bone, t):
            bt = min(t, d.length)
            _, pose, fr = d.posed(role, bt)
            bname = bone if bone in an.model.by else (an.model.plan.to_role.get(bone) if getattr(an.model, 'plan', None) else None)
            if bname is None or bname not in an.model.by:
                raise KeyError(f'{an.name} ({role}) has no bone {bone!r}')
            xf = an.model.transforms(pose)
            pts = [d.point(role, fr, an.model.world(bname, p, pose, xf))
                   for cb, corners, _ in an.model.cubes if cb == bname for p in corners]
            if pts:
                lo = [min(p[i] for p in pts) for i in range(3)]
                hi = [max(p[i] for p in pts) for i in range(3)]
                center = [(lo[i] + hi[i]) * 0.5 for i in range(3)]
                own_r = max((hi[i] - lo[i]) * 0.5 for i in range(3))
                radius = max(4.5 * sz, min(15.0 * sz, max(own_r * 1.65, 5.5 * sz)))
            else:
                piv = tuple(an.model.by[bname].get('pivot', (0.0, 0.0, 0.0)))
                center = list(d.point(role, fr, an.model.world(bname, piv, pose, xf)))
                radius = 6.0 * sz
            yaw = mk.sample_stage(keys, bt)[2]
            return center, radius, yaw

        act = Actor(an.model_name, boxes_at, look=look, size=sz,
                    label=f'{an.name}_{role}' if d.a.name == d.b.name else an.name,
                    _bone_fn=bone_fn, _yaw_fn=lambda t: mk.sample_stage(keys, min(t, d.length))[2])
        act.animal = an
        act.length = d.length
        return act

    return d, [_make('a', looks[0], hidden[0]), _make('b', looks[1], hidden[1])]


# --- scene builder & headless renderer ----------------------------------------------------------------------------------
def build_scene_data(actors, times, black=False, follow=0, bg=None, step=None):
    """Compute all frame matrices/vertices and camera framing data (pure Python, testable without a browser)."""
    frames = []
    mesh_verts = [[] for _ in actors]
    every_pts = [[] for _ in times]

    follow_actor = follow if (isinstance(follow, int) and not isinstance(follow, bool)
                              and 0 <= follow < len(actors) and actors[follow].kind == 'rig' and actors[follow].plays) else None

    for ti, t in enumerate(times):
        rig_mats = []
        at_xz = [0.0, 0.0]
        for ai, a in enumerate(actors):
            if a.kind == 'mesh':
                bx = a.boxes_at(t)
                ps = [p for _, cs, _ in bx for p in cs]
                mesh_verts[ai].append(ps)
                every_pts[ti].extend(ps)
                rig_mats.append(None)
            else:
                rows, travel_xz, _ = a.matrices(t)
                rig_mats.append(rows)
                if ai == follow_actor:
                    at_xz = [-travel_xz[0] / 16.0, travel_xz[1] / 16.0]
        frames.append({'m': rig_mats, 'at': at_xz})

    # Sample bounding box across frames to compute scene fit (blocks) & stage-px extents (for hunt_film/stills)
    lo, hi = [9e9] * 3, [-9e9] * 3
    sample_step = max(1, len(times) // 24)
    for i in range(0, len(times), sample_step):
        ax, az = frames[i]['at']
        for ai, a in enumerate(actors):
            if a.kind == 'mesh':
                for p in mesh_verts[ai][i]:
                    q = [-p[0] / 16.0 - ax, p[1] / 16.0, p[2] / 16.0 - az]
                    lo = [min(lo[j], q[j]) for j in range(3)]
                    hi = [max(hi[j], q[j]) for j in range(3)]
            else:
                m = a.animal.model if a.animal is not None else a.model
                rows = frames[i]['m'][ai]
                index = {b['name']: r for b, r in zip(m.bones, rows)}
                for bone, corners, _ in m.cubes:
                    r = index.get(bone)
                    if r is None:
                        continue
                    for p in corners:
                        q = [r[4 * j] * p[0] + r[4 * j + 1] * p[1] + r[4 * j + 2] * p[2] + r[4 * j + 3] for j in range(3)]
                        every_pts[i].append(q)
                        q_blk = [-q[0] / 16.0 - ax, q[1] / 16.0, q[2] / 16.0 - az]
                        lo = [min(lo[j], q_blk[j]) for j in range(3)]
                        hi = [max(hi[j], q_blk[j]) for j in range(3)]

    if lo[0] > 1e8:
        lo, hi = [-0.5, 0.0, -0.5], [0.5, 1.0, 0.5]
    low = min(0.0, lo[1])
    fit = {
        'x': (lo[0] + hi[0]) / 2.0,
        'y': (low + hi[1]) / 2.0,
        'z': (lo[2] + hi[2]) / 2.0,
        'h': hi[1] - low + 0.3,
        'r': max(hi[2] - lo[2], hi[0] - lo[0]) / 2.0 + 0.15,
    }

    actor_blobs = []
    for ai, a in enumerate(actors):
        blob = a.data()
        if a.kind == 'mesh':
            packed = b''.join(struct.pack(f'<{3 * len(ps)}f', *[v for p in ps for v in p]) for ps in mesh_verts[ai])
            blob['at'] = base64.b64encode(packed).decode()
        actor_blobs.append(blob)

    scene_obj = next((a.scene for a in actors if a.scene), None)
    step_val = list(step) if step is not None else (list(scene_obj.step) if scene_obj and scene_obj.step else None)
    data = {
        'actors': actor_blobs,
        'frames': frames,
        'fit': fit,
        'black': bool(black),
        'bg': bg,
        'step': step_val,
    }
    return data, every_pts


def build_html(data):
    three = (ROOT / 'tools/vendor/three.min.js').read_text(encoding='utf-8')
    return (PAGE.replace('%THREE%', three)
                .replace('%DATA%', json.dumps(data, separators=(',', ':')))
                .replace('%VIEWS%', json.dumps(VIEWS, separators=(',', ':'))))


class Look:
    """Headless browser page open with these actors posed at these moments."""

    def __init__(self, actors, times, black=False, size=(1280, 720), follow=0, bg=None, step=None):
        self.actors = actors
        self.times = times
        self.data, self.every_pts = build_scene_data(actors, times, black=black, follow=follow, bg=bg, step=step)
        self.work = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        page = Path(self.work.name) / 'look.html'
        page.write_text(build_html(self.data), encoding='utf-8')
        self.browser = viewer_shot.Browser(os.path.join(self.work.name, 'profile'), '%d,%d' % size, gpu=True)
        self.browser.call('Page.navigate', url=page.resolve().as_uri())
        import time
        for _ in range(200):
            try:
                if self.browser.evaluate(f'(window.loaded || 0) >= {len(actors)}'):
                    break
            except RuntimeError:
                pass
            time.sleep(0.05)
        else:
            self.close()
            raise SystemExit('the picture page did not load')

    def picture(self, cells, w, h, kind='image/png'):
        return base64.b64decode(self.browser.evaluate(f'sheet({json.dumps(cells)},{w},{h},"{kind}")').split(',', 1)[1])

    def close(self):
        try:
            self.browser.close()
        finally:
            self.work.cleanup()


# --- Stage (coat_film live-pose studio, powered by the unified Three.js renderer) ---------------------------------------
def font(size):
    from PIL import ImageFont
    for name in ('arial.ttf', 'segoeui.ttf'):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


class Stage:
    """Live multi-actor stage before fixed/named cameras (coat_film API): pose actors frame by frame, hide parts
    mid-meal, shoot picture sheets, close-ups, or mp4s in one browser session."""

    def __init__(self, actors, cams=('side',), size=(640, 420), middle=(0, 0, 0), black=False, near=1.0):
        self.actors, self.size, self.black = list(actors), size, black
        self.cams = [self._cam(c, middle, near) for c in cams]

    @staticmethod
    def _cam(c, m, near):
        if isinstance(c, str):
            if c in STAGE_CAMS:
                c = dict(STAGE_CAMS[c])
            elif c in VIEWS:
                yaw, pitch = VIEWS[c]
                a, p = math.radians(yaw), math.radians(pitch)
                dist = 150.0
                # Convert Three.js offset back to stage px (negating X)
                fx = -math.sin(a) * math.cos(p) * dist
                fy = 9.0 + math.sin(p) * dist
                fz = -math.cos(a) * math.cos(p) * dist
                c = {'from': (fx, fy, fz), 'to': (0, 9, 0), 'fov': 24, 'hideGround': c == 'under'}
            else:
                raise KeyError(f'Unknown Stage camera {c!r}')
        else:
            c = dict(c)
        if not c.pop('fixed', False):
            c['from'] = [(c['from'][i] - c['to'][i]) * near + c['to'][i] + m[i] for i in range(3)]
            c['to'] = [c['to'][i] + m[i] for i in range(3)]
        out = {'from': list(c['from']), 'to': list(c['to']), 'fov': c.get('fov', 24)}
        if c.get('hideGround'):
            out['hideGround'] = True
        return out

    def __enter__(self):
        self.tmp = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        w, h = self.size
        actor_blobs = []
        for i, a in enumerate(self.actors):
            b = a.data()
            if self.black:
                b['blackColor'] = '#9a9488' if i else '#0c0c0c'
            actor_blobs.append(b)
        data = {
            'actors': actor_blobs,
            'frames': [],
            'fit': {'x': 0, 'y': 0.5, 'z': 0, 'h': 1.5, 'r': 1.5},
            'black': bool(self.black),
            'bg': '#f6f3ec' if self.black else None,
            'step': None,
        }
        page = Path(self.tmp.name) / 'stage.html'
        page.write_text(build_html(data), encoding='utf-8')
        self.b = viewer_shot.Browser(str(Path(self.tmp.name) / 'p'), f'{w},{h}', gpu=True)
        self.b.call('Page.navigate', url=page.resolve().as_uri())
        import time
        for _ in range(200):
            try:
                if self.b.evaluate(f'(window.loaded || 0) >= {len(self.actors)} && typeof window.shotLive === "function"'):
                    break
            except RuntimeError:
                pass
            time.sleep(0.05)
        else:
            self.__exit__()
            raise SystemExit('the stage page did not load')
        return self

    def __exit__(self, *_):
        try:
            self.b.close()
        finally:
            self.tmp.cleanup()

    def jpegs(self, poses, cams=None, hidden=None):
        """One moment from each camera: poses {actor's label: pose}; omitted actors stay at rest."""
        ms = [a.matrices_for_pose(poses.get(a.label, {}), hidden=(hidden or {}).get(a.label)) for a in self.actors]
        w, h = self.size
        got = self.b.evaluate(f'shotLive({json.dumps(ms, separators=(",", ":"))},{json.dumps(cams or self.cams)},{w},{h},"image/jpeg")')
        return [base64.b64decode(s) for s in got]

    def pictures(self, poses, cams=None, hidden=None):
        from PIL import Image
        return [Image.open(io.BytesIO(j)).convert('RGB') for j in self.jpegs(poses, cams, hidden)]

    def sheet(self, moments, out, cols=4, titles=None, scale=1.0, hidden=None):
        """A picture sheet: a row of cameras' pictures per moment block."""
        from PIL import Image, ImageDraw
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
        """The mp4: cameras side by side at real speed, then slow times slower."""
        from PIL import Image, ImageDraw
        w, h = self.size
        k = len(self.cams)
        out = Path(out)
        out.parent.mkdir(parents=True, exist_ok=True)
        ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(fps), '-i', '-',
                               '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-movflags', '+faststart',
                               str(out)], stdin=subprocess.PIPE)
        f = font(18)
        passes = [(1.0, 0.0, seconds)] + ([(slow, *(slow_span or (0.0, seconds)))] if slow and slow != 1 else [])
        try:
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
        finally:
            ff.stdin.close()
        if ff.wait():
            raise SystemExit('ffmpeg could not make the video')
        return out


# --- close-up contact camera (--close / close_look) ---------------------------------------------------------------------
def _parse_bone_target(actors, target):
    """Parse '<bone>' or '<actor_index_or_name>:<bone>' -> (actor_index, bone_name)."""
    if ':' in target:
        who, bone = target.split(':', 1)
        idx = None
        if who.isdigit():
            idx = int(who)
        elif who.lower() == 'a':
            idx = 0
        elif who.lower() == 'b':
            idx = 1
        else:
            for i, a in enumerate(actors):
                if who in (a.label, a.name, a.model_name):
                    idx = i
                    break
        if idx is None or not (0 <= idx < len(actors)):
            names = [f'{i}:{a.label}' for i, a in enumerate(actors)]
            raise SystemExit(f'No actor {who!r} for --close {target!r} (have: {", ".join(names)})')
        if not actors[idx].has_bone(bone):
            raise SystemExit(f'Actor {actors[idx].label!r} has no bone {bone!r}')
        return idx, bone
    for i, a in enumerate(actors):
        if a.has_bone(target):
            return i, target
    raise SystemExit(f'No actor on stage has bone {target!r}')


def close_specs(actors, bone, times=None, views=('side', 'other', 'under'), radius=None, zoom=1.0,
                align=True, duet_obj=None, labels=None):
    """Compute exact per-timestamp close-up camera specs and labels (pure Python, testable offline).
    Returns (resolved_times, resolved_labels, per_time_per_view_cam_dicts).
    """
    use_beats = (duet_obj is not None) and (bone in (None, '', 'beats', 'contact', 'auto'))
    contact_beats = [b for b in duet_obj.spec.get('beats', []) if b.get('kind') == 'contact'] if duet_obj else []

    if use_beats:
        if not contact_beats:
            all_beats = duet_obj.spec.get('beats', [])
            if not all_beats:
                raise SystemExit(f'Duet {duet_obj.name!r} has no contact beats; specify --bone <bone>')
            contact_beats = all_beats
        if times is None:
            times = [min(float(b['t']), duet_obj.length) for b in contact_beats]
            beat_rows = contact_beats
        else:
            # Match each requested time to its nearest contact beat
            beat_rows = [min(contact_beats, key=lambda b: abs(float(b['t']) - t)) for t in times]
        resolved_labels = labels if labels is not None else [
            f'{b.get("name", "beat")}  {t:.2f}s' + (f'  ({b["bone_a"]}/{b["bone_b"]})' if 'bone_a' in b else '')
            for t, b in zip(times, beat_rows)
        ]
    else:
        if times is None:
            if contact_beats:
                times = [min(float(b['t']), duet_obj.length) for b in contact_beats]
            else:
                length = max((a.length for a in actors), default=0.0)
                times = [length * k / 3.0 for k in range(4)] if length > 0 else [0.0]
        idx, bname = _parse_bone_target(actors, bone)
        resolved_labels = labels if labels is not None else [f'{bone}  {t:.2f}s' for t in times]

    per_t = []
    for ti, t in enumerate(times):
        if use_beats:
            b = beat_rows[ti]
            if 'bone_a' in b and 'bone_b' in b and len(actors) >= 2:
                ca, ra, yaw_a = actors[0].bone_frame(b['bone_a'], t)
                cb, rb, _ = actors[1].bone_frame(b['bone_b'], t)
                center = [(ca[j] + cb[j]) * 0.5 for j in range(3)]
                half_sep = math.dist(ca, cb) * 0.5
                rad_px = max(5.5, min(16.0, max(half_sep + max(ra, rb) * 0.95, 6.5)))
                yaw_deg = yaw_a
            else:
                center, rad_px, yaw_deg = actors[0].bone_frame('head', t)
        else:
            center, rad_px, yaw_deg = actors[idx].bone_frame(bname, t)
        final_r = (float(radius) if radius is not None else rad_px) / max(0.1, float(zoom))
        yaw_offset = -yaw_deg if align else 0.0
        row = []
        for v in views:
            row.append({
                'view': v,
                'target': [round(c, 4) for c in center],
                'radius': round(final_r, 4),
                'yawOffset': round(yaw_offset, 3),
                'fov': 26,
                'hideGround': (v == 'under'),
            })
        per_t.append(row)
    return list(times), resolved_labels, per_t


def close_look(actors, bone=None, times=None, views=('side', 'other', 'under'), out='close.png',
               cell=(480, 360), cols=None, plain=False, black=False, labels=None, radius=None,
               zoom=1.0, align=True, duet_obj=None):
    """Tight centered close-up contact sheet tracking a bone (or duet contact beats) from left (side),
    right (other), below (under, with ground hidden & soft underside fill light), and optional front."""
    if isinstance(actors, Actor):
        actors = [actors]
    times, resolved_labels, per_t = close_specs(
        actors, bone, times=times, views=views, radius=radius, zoom=zoom,
        align=align, duet_obj=duet_obj, labels=labels)
    look = Look(actors, times, black=black, follow=False)
    try:
        cols = cols or min(len(times), 4 if len(views) == 1 else len(times))
        rows = (len(times) + cols - 1) // cols
        cells = []
        for v_idx, v in enumerate(views):
            for i, t in enumerate(times):
                words = '' if plain else (f'{v}  {resolved_labels[i]}' if v_idx == 0 else v)
                cells.append([i, per_t[i][v_idx], (i % cols) * cell[0], (v_idx * rows + i // cols) * cell[1], *cell, words])
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        Path(out).write_bytes(look.picture(cells, cols * cell[0], rows * len(views) * cell[1]))
    finally:
        look.close()
    return out


# --- sheets, boards, videos, stills & films -----------------------------------------------------------------------------
def board(out, animal, poses, labels=None, model=None, views=('side', 'hero'), black=False, cell=(420, 340), cols=None):
    """A picture of key poses side by side, a row per view."""
    return sheet([Still(animal, poses, model)], list(range(len(poses))), views, out, cell, cols, not labels, black, labels)


def sheet(actors, times, views=('hero',), out='look.png', cell=(480, 360), cols=None, plain=False, black=False,
          labels=None, follow=0):
    if isinstance(actors, Actor):
        actors = [actors]
    look = Look(actors, times, black, follow=follow)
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


def video(actors, views=('hero', 'side'), out='look.mp4', size=(1280, 720), slow=4.0, name='', follow=0, *,
          sound=None, ref=None, cycle=None, ref_label=None, duet_obj=None):
    """The move at real speed, then slowed: first view large, the others beside it.
    Optional post-processing:
      sound:  cue string ("0.35:spotted_hyena_bite,0.85:thud"), list of (t, sound, gain), or "auto" (duet beats)
      ref:    real wildlife reference video path synced side-by-side via cycle=(start_s, end_s)
    """
    if isinstance(actors, Actor):
        actors = [actors]
    length = max((a.length for a in actors), default=1.0)
    fps, times = 60, []
    n_normal = int(length * 1.0 * fps) + 1 + int(0.35 * fps)
    for rate in ([1.0, slow] if slow > 1 else [1.0]):
        times += [(min(length, k / fps / rate), rate) for k in range(int(length * rate * fps) + 1 + int(0.35 * fps))]
    look = Look(actors, [t for t, _ in times], follow=follow)
    w, h = size
    main_w = w if len(views) == 1 else int(w * 0.64) // 2 * 2
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    pipe = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-framerate', str(fps), '-c:v', 'mjpeg', '-i', '-',
                             '-c:v', 'libx264', '-crf', '19', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-movflags', '+faststart',
                             str(out)], stdin=subprocess.PIPE)
    try:
        for i, (t, rate) in enumerate(times):
            words = (name + '   ' if name else '') + ('normal speed' if rate == 1 else f'{rate:g} times slower') + f'   {t:.2f} s'
            cells = [[i, views[0], 0, 0, main_w, h, words]]
            for k, v in enumerate(views[1:]):
                each = h // (len(views) - 1)
                cells.append([i, v, main_w, k * each, w - main_w, each, ''])
            pipe.stdin.write(look.picture(cells, w, h, 'image/jpeg'))
    finally:
        pipe.stdin.close()
        look.close()
    if pipe.wait():
        raise SystemExit('ffmpeg could not make the video')
    slow_gap = max(0.0, n_normal / fps - length)
    if sound:
        import film_media
        if isinstance(sound, str):
            if sound.strip().lower() == 'auto':
                if duet_obj is None:
                    raise SystemExit('--sound auto requires a duet (or pass explicit "t:sound,..." cues)')
                cues = film_media.cues_from_beats(duet_obj.a.name, duet_obj.name)
            else:
                cues = film_media.parse_sound_cues(sound)
        else:
            cues = list(sound)
        if cues:
            film_media.mix_sound(out, out, cues, slow=slow if slow > 1 else 1, normal_dur=length, slow_gap=slow_gap)
    if ref:
        import film_media
        if cycle is None:
            raise SystemExit('--ref requires --cycle <start_s,end_s>')
        cyc = tuple(float(v) for v in cycle.split(',')) if isinstance(cycle, str) else tuple(cycle)
        film_media.side_by_side_ref(out, ref, out, cycle=cyc, clip_length=length,
                                    slow=slow if slow > 1 else 1, normal_dur=length, slow_gap=slow_gap,
                                    label=ref_label)
    return out


def _zoom(half, cam, aspect):
    """Half height (px) the camera must see to take in a box of these half sizes from direction cam."""
    d = lab.normalize(cam)
    right = lab.normalize(lab.cross((0, 1, 0), d))
    up = lab.cross(d, right)
    wide = sum(abs(right[i]) * half[i] for i in range(3))
    high = sum(abs(up[i]) * half[i] for i in range(3))
    return max(high, wide / aspect) * 1.08 + 0.12 * sum(abs(d[i]) * half[i] for i in range(3))


def _hunt_framing(actors, times, follow):
    """Compute per-frame target centers (stage px) and bounding half-sizes (stage px) like hunt_film."""
    every = []
    for t in times:
        pts = [p for a in actors for _, cs, _ in a.boxes_at(t) for p in cs]
        every.append(pts)
    mid = [[(min(p[i] for p in ps) + max(p[i] for p in ps)) / 2.0 for i in range(3)] for ps in every]
    if follow:
        a, b = mid[0], mid[-1]
        span = (times[-1] - times[0]) or 1.0
        at = [[a[i] + (b[i] - a[i]) * (times[k] - times[0]) / span for i in range(3)] for k in range(len(mid))]
    else:
        ps = [p for row in every for p in row]
        c = [(min(p[i] for p in ps) + max(p[i] for p in ps)) / 2.0 for i in range(3)]
        at = [c] * len(mid)
    seen = [[max(abs(p[i] - at[k][i]) for p in every[k]) for i in range(3)] for k in range(len(times))]
    half = [max(s[i] for s in seen) for i in range(3)]
    return at, half


def stills(actors, times, path, cams=('side', 'three'), black=False, cols=None, w=480, h=340,
           label=True, follow=False, zoom=1.0, fov=22):
    """Multi-actor stills sheet (hunt_film API) rendered via the unified Three.js studio."""
    from PIL import Image, ImageDraw
    at, half = _hunt_framing(actors, times, follow)
    cols = cols or min(len(times), 4)
    rows = (len(times) + cols - 1) // cols
    look = Look(actors, times, black=black, size=(w, h), follow=False, bg='#f4f1ea' if black else None)
    try:
        cells = []
        for ci, cam in enumerate(cams):
            d = CAMS[cam] if isinstance(cam, str) else cam
            r = _zoom(half, d, w / h) / zoom
            is_under = (cam == 'under') or (isinstance(d, (tuple, list)) and d[1] < -0.5)
            for k, t in enumerate(times):
                spec = {'dir': list(d), 'target': at[k], 'radius': r, 'fov': fov, 'hideGround': is_under}
                words = f'{t:.2f} s' if (label and not black) else ''
                cells.append([k, spec, w * (k % cols), h * (k // cols + rows * ci), w, h, words])
        raw = look.picture(cells, w * cols, h * rows * len(cams), 'image/png')
    finally:
        look.close()
    im = Image.open(io.BytesIO(raw)).convert('RGB')
    dr = ImageDraw.Draw(im)
    for x in range(1, cols):
        dr.line([(w * x, 0), (w * x, im.height)], fill=(250, 250, 250), width=2)
    for y in range(1, rows * len(cams)):
        dr.line([(0, h * y), (im.width, h * y)], fill=(250, 250, 250), width=2)
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    im.save(path)
    print('wrote', path)
    return path


def film(actors, seconds, path, cams=('side', 'three'), slow=3, follow=False, w=640, h=480,
         title='', zoom=1.0, plays=1, fps=60, fov=22):
    """Multi-actor mp4 film (hunt_film API) rendered via the unified Three.js studio."""
    path = Path(path).resolve()
    path.parent.mkdir(parents=True, exist_ok=True)
    real = [k / fps for k in range(round(seconds * fps))]
    slowed = [k / (30 * slow) for k in range(round(seconds * 30 * slow))] if slow > 1 else []
    times = sorted(set(real + slowed))
    index = {t: k for k, t in enumerate(times)}
    at, half = _hunt_framing(actors, times, follow)
    cam_dirs = [(c, CAMS[c] if isinstance(c, str) else c) for c in cams]
    cam_radii = [_zoom(half, d, w / h) / zoom for _, d in cam_dirs]
    W, H = w * len(cams), h
    look = Look(actors, times, black=False, size=(W, H), follow=False)
    pipe = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-framerate', '60', '-c:v', 'mjpeg', '-i', '-',
                             '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-movflags', '+faststart',
                             str(path)], stdin=subprocess.PIPE)
    order = [('real', index[t]) for _ in range(plays) for t in real for _ in range(max(1, 60 // fps))]
    if slowed:
        order += [('real', index[real[-1]])] * 20 + [('slow', index[t]) for t in slowed for _ in range(2)]
    cache = {}
    try:
        for kind_name, k in order:
            key = (kind_name, k)
            if key not in cache:
                words = (f'{title}   ' if title else '') + f'{times[k]:.1f} s   ' + (
                    'normal speed' if kind_name == 'real' else f'{slow:g} times slower')
                cells = []
                for ci, ((cname, d), r) in enumerate(zip(cam_dirs, cam_radii)):
                    spec = {'dir': list(d), 'target': at[k], 'radius': r, 'fov': fov,
                            'hideGround': (cname == 'under') or d[1] < -0.5}
                    cells.append([k, spec, w * ci, 0, w, h, words if ci == 0 else ''])
                cache[key] = look.picture(cells, W, H, 'image/jpeg')
            pipe.stdin.write(cache[key])
    finally:
        pipe.stdin.close()
        look.close()
    if pipe.wait():
        raise SystemExit('ffmpeg could not make the video')
    print(f'wrote {path} ({len(order) / 60:.1f} s, {path.stat().st_size // 1024} KB)')
    return path


def duet(animal, name, path, looks=(None, None), more=(), **kw):
    """Film a body plan duet (hunt_film API) with optional extra actors/props."""
    d, actors = duet_actors(animal, name, looks)
    return film([*actors, *more], d.length, path, **kw)


def _sample_scene(actors, fps=24, follow=0):
    if isinstance(actors, Actor):
        actors = [actors]
    length = max((a.length for a in actors), default=0.0)
    if length <= 1e-6:
        times = [0.0]
    else:
        n = max(2, round(length * fps))
        times = [length * k / n for k in range(n + 1)]
    data, _ = build_scene_data(actors, times, black=False, follow=follow)
    data['times'] = [round(t, 4) for t in times]
    data['length'] = round(length, 4)
    return data


def interactive(actors, out='review.html', *, fps=24, title='Animation Studio Review', name=None,
                beats=None, duet_obj=None, compare_actors=None, compare_labels=None,
                default_view='hero', follow=0, chapters=None):
    """Write a self-contained interactive 3D HTML review viewer (single scene, duet with contact beats,
    multi-chapter reel, or synchronized A/B take comparison) usable directly in Antigravity's sidebar."""
    import review_html
    if chapters is not None:
        return review_html.write_review_html(out, chapters, title=title, default_view=default_view)
    if isinstance(actors, Actor):
        actors = [actors]
    scene_a = _sample_scene(actors, fps=fps, follow=follow)
    if beats is None and duet_obj is not None:
        beats = review_html.beats_from_duet(duet_obj, actors)
    if compare_actors is not None:
        if isinstance(compare_actors, Actor):
            compare_actors = [compare_actors]
        scene_b = _sample_scene(compare_actors, fps=fps, follow=follow)
        la, lb = compare_labels or (name or actors[0].label, compare_actors[0].label)
        ch = review_html.chapter_from_scene(name or f'{la} vs {lb}', scene_a, beats=beats,
                                            compare={'label_a': la, 'scene_a': scene_a, 'label_b': lb, 'scene_b': scene_b})
        return review_html.write_review_html(out, [ch], title=title, default_view=default_view)
    ch = review_html.chapter_from_scene(name or (duet_obj.name if duet_obj else actors[0].label), scene_a, beats=beats)
    return review_html.write_review_html(out, [ch], title=title, default_view=default_view)


# --- CLI parsing --------------------------------------------------------------------------------------------------------
def actor_of(words, model=None, speed=None, look=None, size=None, hidden=()):
    """Parse '<animal>:<clip>[+<clip>*n][@x,z[,yaw]]', static '<model>[@x,z[,yaw]]', or
    '<path/to/file.bbmodel>[:<anim>][@x,z[,yaw]]' into an Actor."""
    place = (0.0, 0.0, 0.0)
    if '@' in words:
        words, loc = words.rsplit('@', 1)
        nums = [float(v) for v in loc.split(',')]
        place = (nums[0], nums[1] if len(nums) > 1 else 0.0, nums[2] if len(nums) > 2 else 0.0)
    low = words.lower()
    if '.bbmodel' in low:
        idx = low.index('.bbmodel') + len('.bbmodel')
        bb_path = words[:idx]
        rest = words[idx:]
        clip_name = rest[1:] if rest.startswith(':') else None
        return bbmodel_actor(bb_path, clip_name=clip_name, texture=look, size=size if size is not None else 1.0,
                             place=place, hidden=hidden)
    if ':' not in words:
        return Actor(words, plays=None, model=model, place=place, look=look, size=size, hidden=hidden)
    animal, plays = words.split(':', 1)
    out = []
    for p in plays.split('+'):
        name, _, much = p.partition('*')
        out.append((name, float(much) if much else 1.0))
    return Actor(animal, out, model=model, speed=speed, place=place, look=look, size=size, hidden=hidden)


def _parse_cli(argv):
    flags = {'--plain', '--black', '--no-align'}
    pos, opt, i = [], {}, 0
    while i < len(argv):
        tok = argv[i]
        if tok in flags:
            opt[tok[2:].replace('-', '_')] = True
            i += 1
        elif tok == '--close' and (i + 1 >= len(argv) or argv[i + 1].startswith('--')):
            opt['close'] = 'beats'
            i += 1
        elif tok.startswith('--'):
            if i + 1 >= len(argv):
                raise SystemExit(f'Missing value for {tok}')
            opt[tok[2:].replace('-', '_')] = argv[i + 1]
            i += 2
        else:
            pos.append(tok)
            i += 1
    return pos, opt


def _resolve_duet_spec(pos, opt):
    duet_arg = opt.get('duet')
    if duet_arg and ':' in duet_arg:
        animal, dname = duet_arg.split(':', 1)
    elif duet_arg:
        if not pos:
            raise SystemExit('--duet <name> needs an animal name (or use --duet <animal>:<name>)')
        animal, dname = pos[0], duet_arg
    elif len(pos) >= 2:
        animal, dname = pos[0], pos[1]
    elif len(pos) == 1 and ':' in pos[0]:
        animal, dname = pos[0].split(':', 1)
    else:
        raise SystemExit('duet needs <animal> <duet_name> (or <animal>:<duet_name>)')
    looks = tuple((opt['looks'].split(',') + [None, None])[:2]) if 'looks' in opt else (None, None)
    looks = tuple(v or None for v in looks)
    return duet_actors(animal, dname, looks=looks)


def main(argv):
    if len(argv) < 2 or argv[0] not in ('sheet', 'video', 'duet', 'close', 'interactive'):
        print(__doc__)
        return 1
    cmd = argv[0]
    pos, opt = _parse_cli(argv[1:])
    pair = lambda s: tuple(int(v) for v in s.split('x'))  # noqa: E731
    hidden = [h for h in opt.get('hidden', '').split(',') if h]
    speed = float(opt['speed']) if 'speed' in opt else None
    size_scale = float(opt['size']) if ('size' in opt and 'x' not in opt['size']) else None
    times = [float(v) for v in opt['times'].split(',')] if 'times' in opt else None
    radius = float(opt['radius']) if 'radius' in opt else None
    zoom = float(opt.get('zoom', 1.0))
    align = not opt.get('no_align', False)

    if cmd == 'interactive':
        d = None
        if 'duet' in opt:
            d, actors = _resolve_duet_spec(pos, opt)
        else:
            if not pos:
                raise SystemExit('interactive needs at least one <animal>:<clip> (or --duet <animal>:<name>)')
            actors = [actor_of(w, opt.get('model') if idx == 0 else None, speed,
                               opt.get('look') if idx == 0 else None, size_scale if idx == 0 else None,
                               hidden if idx == 0 else ())
                      for idx, w in enumerate(pos)]
        comp_actors, comp_labels = None, None
        if 'compare_duet' in opt:
            ca, cd = opt['compare_duet'].split(':', 1)
            _, comp_actors = duet_actors(ca, cd)
            comp_labels = (d.name if d else pos[0], cd)
        elif 'compare' in opt:
            comp_actors = [actor_of(opt['compare'], opt.get('model'), speed, opt.get('look'), size_scale, hidden)]
            comp_labels = (d.name if d else pos[0], opt['compare'])
        follow = 0 if (d is None and len(actors) == 1) else False
        out = opt.get('out', f'{d.name}_review.html' if d else 'review.html')
        print(interactive(actors, out=out, fps=int(opt.get('fps', 24)),
                          title=opt.get('title', d.name if d else 'Animation Studio Review'),
                          name=opt.get('name', d.name if d else None),
                          duet_obj=d, compare_actors=comp_actors, compare_labels=comp_labels,
                          default_view=opt.get('view', 'hero'), follow=follow))
        return 0

    if cmd == 'duet':
        d, actors = _resolve_duet_spec(pos, opt)
        if 'close' in opt or 'bone' in opt:
            bone = opt.get('bone') or opt.get('close')
            views = opt.get('views', 'side,other,under').split(',')
            out = opt.get('out', f'{d.name}_close.png')
            print(close_look(actors, bone=bone, times=times, views=views, out=out,
                             cell=pair(opt.get('cell', '480x360')),
                             cols=int(opt['cols']) if 'cols' in opt else None,
                             plain=opt.get('plain', False), black=opt.get('black', False),
                             radius=radius, zoom=zoom, align=align, duet_obj=d))
            return 0
        out = opt.get('out', f'{d.name}.png' if times is not None else f'{d.name}.mp4')
        if times is not None or Path(out).suffix.lower() in ('.png', '.jpg', '.jpeg'):
            ts = times if times is not None else [d.length * k / 7.0 for k in range(8)]
            views = opt.get('views', 'hero,side').split(',')
            print(sheet(actors, ts, views, out, pair(opt.get('cell', '480x360')),
                        int(opt['cols']) if 'cols' in opt else None,
                        opt.get('plain', False), opt.get('black', False), follow=False))
        else:
            views = opt.get('views', 'hero,side').split(',')
            print(video(actors, views, out, pair(opt.get('size', '1280x720')) if 'x' in opt.get('size', '1280x720') else (1280, 720),
                        float(opt.get('slow', 3)), opt.get('name', d.name), follow=False,
                        sound=opt.get('sound'), ref=opt.get('ref'), cycle=opt.get('cycle'),
                        ref_label=opt.get('ref_label'), duet_obj=d))
        return 0

    if cmd == 'close':
        d = None
        if 'duet' in opt:
            d, actors = _resolve_duet_spec(pos, opt)
            bone = opt.get('bone') or opt.get('close') or 'beats'
        else:
            bone = opt.get('bone') or opt.get('close')
            actor_specs = list(pos)
            if bone is None and len(actor_specs) >= 2 and '+' not in actor_specs[-1] and '*' not in actor_specs[-1]:
                bone = actor_specs.pop()
            if not actor_specs:
                raise SystemExit('close needs at least one <animal>:<clip> (or --duet <name>)')
            actors = [actor_of(w, opt.get('model') if idx == 0 else None, speed,
                               opt.get('look') if idx == 0 else None, size_scale if idx == 0 else None,
                               hidden if idx == 0 else ())
                      for idx, w in enumerate(actor_specs)]
            if bone is None:
                bone = 'head'
        views = opt.get('views', 'side,other,under').split(',')
        print(close_look(actors, bone=bone, times=times, views=views, out=opt.get('out', 'close.png'),
                         cell=pair(opt.get('cell', '480x360')),
                         cols=int(opt['cols']) if 'cols' in opt else None,
                         plain=opt.get('plain', False), black=opt.get('black', False),
                         radius=radius, zoom=zoom, align=align, duet_obj=d))
        return 0

    # sheet or video (1 or N actors, or --duet)
    d = None
    if 'duet' in opt:
        d, actors = _resolve_duet_spec(pos, opt)
    else:
        if not pos:
            raise SystemExit(f'{cmd} needs at least one <animal>:<clip>')
        actors = [actor_of(w, opt.get('model') if idx == 0 else None, speed,
                           opt.get('look') if idx == 0 else None, size_scale if idx == 0 else None,
                           hidden if idx == 0 else ())
                  for idx, w in enumerate(pos)]

    if cmd == 'sheet':
        if 'close' in opt:
            views = opt.get('views', 'side,other,under').split(',')
            print(close_look(actors, bone=opt['close'], times=times, views=views, out=opt.get('out', 'look.png'),
                             cell=pair(opt.get('cell', '480x360')),
                             cols=int(opt['cols']) if 'cols' in opt else None,
                             plain=opt.get('plain', False), black=opt.get('black', False),
                             radius=radius, zoom=zoom, align=align, duet_obj=d))
            return 0
        length = max((a.length for a in actors), default=0.0)
        ts = times if times is not None else ([length * k / 7.0 for k in range(8)] if length > 0 else [0.0])
        follow = 0 if (d is None and len(actors) == 1) else False
        print(sheet(actors, ts, opt.get('views', 'hero').split(','), opt.get('out', 'look.png'),
                    pair(opt.get('cell', '480x360')), int(opt['cols']) if 'cols' in opt else None,
                    opt.get('plain', False), opt.get('black', False), follow=follow))
    else:
        follow = 0 if (d is None and len(actors) == 1) else False
        vsize = pair(opt['size']) if ('size' in opt and 'x' in opt['size']) else (1280, 720)
        print(video(actors, opt.get('views', 'hero,side').split(','), opt.get('out', 'look.mp4'),
                    vsize, float(opt.get('slow', 4)), opt.get('name', d.name if d else ''), follow=follow,
                    sound=opt.get('sound'), ref=opt.get('ref'), cycle=opt.get('cycle'),
                    ref_label=opt.get('ref_label'), duet_obj=d))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
