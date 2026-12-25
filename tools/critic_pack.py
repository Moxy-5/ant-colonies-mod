"""One-command animation critique bundle builder (ANIMATION-GUIDE.md steps 6-9).

Runs offline geometric/physics checks (clip_check.py), weight & unison feel metrics
(feel_report.py), and real-coat visual review renders (clip_look.py + review_html.py)
in one invocation, writing a structured critique pack into --out.

CLI:
    python tools/critic_pack.py <animal> <clip> [--out <dir>] [--model <geo>] [--close <bone>]
                                [--sound <t:snd,...>] [--ref <video> --cycle <s0,s1>]
                                [--views hero,side] [--slow 3] [--fps 24]
                                [--no-video] [--no-browser] [--switches]
    python tools/critic_pack.py <animal> --duet <duet_name> [--out <dir>]
                                [--sound auto|<t:snd,...>] [--ref <video> --cycle <s0,s1>]
                                [--views hero,side] [--slow 3] [--fps 24]
                                [--no-video] [--no-browser]

Public Python API:
    extract_clip_diagnostics(animal_name, clip_name, model=None, switches=False) -> dict
    extract_duet_diagnostics(animal_name, duet_name) -> dict
    build_critic_pack(animal_name, clip_name=None, *, duet_name=None, out_dir=None,
                      model=None, close_bone=None, sound=None, ref=None, cycle=None,
                      views=('hero', 'side'), slow=3.0, fps=24, switches=False,
                      make_video=True, use_browser=True) -> dict
"""
import json
import math
import os
import re
import sys
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_check as cc  # noqa: E402
import clip_look as cl  # noqa: E402
import feel_report as fr  # noqa: E402
import review_html  # noqa: E402

try:
    from recording import SLIDE_PX as REC_SLIDE_PX  # noqa: E402
except ImportError:
    REC_SLIDE_PX = 0.15


# --- helpers ----------------------------------------------------------------------------------------------------------
def _normalize_bone(animal, name):
    """Resolve a geo bone name, plan role name, or foot key to the model's internal bone name."""
    if not name:
        return name
    if name in animal.model.by:
        return name
    if name in animal.feet:
        return animal.feet[name]
    plan = getattr(animal.model, 'plan', None)
    if plan is not None:
        if name in plan.to_role and plan.to_role[name] in animal.model.by:
            return plan.to_role[name]
        if name in plan.to_bone and plan.to_bone[name] in animal.model.by:
            return plan.to_bone[name]
    return name


def _dedup_faults(faults):
    seen = set()
    out = []
    for f in faults:
        key = (round(float(f['t']), 3), f['kind'], int(f['actor']), tuple(f['bones']), f['label'])
        if key in seen:
            continue
        seen.add(key)
        out.append(f)
    out.sort(key=lambda item: (item['t'], item['kind'], item['actor']))
    return out


def _pick_close_bone(actor, animal, explicit=None):
    """Choose the best default close-up bone for a single clip (explicit > carry > head > plan head > root)."""
    if explicit:
        return explicit
    for cand in ('carry', 'head'):
        if actor.has_bone(cand):
            return cand
    head_spec = animal.plan_data.get('head') if animal is not None else None
    if isinstance(head_spec, dict) and head_spec.get('bone') and actor.has_bone(head_spec['bone']):
        return head_spec['bone']
    if isinstance(head_spec, str) and actor.has_bone(head_spec):
        return head_spec
    if animal is not None and animal.model.bones:
        return animal.model.bones[0]['name']
    return 'head'


def _single_clip_foot_trails(animal, clip_name, pl, planted):
    """Sample stage-space ground foot trails from clip_check's planted tracks using its exact moving-ground rule."""
    sc = pl.scene
    if not animal.feet or sc.kind in ('open_water', 'air') or pl.kind == 'dig':
        return []
    walk_speed = cc.ground_speed(animal, clip_name, pl.clip)
    size = float(animal.size)
    # Match clip_check's per-tick slide threshold:
    # - walks: moving-frame tolerance max(SLIDE_PX, WALK_PLANTED * walk_speed * 0.05)
    # - arc turns: recording.SLIDE_PX (0.15 px/tick)
    # - other clips: DUET_SLIDE_PX (0.30 px/tick)
    if walk_speed is not None:
        thresh = max(REC_SLIDE_PX, cc.WALK_PLANTED * walk_speed * 0.05) * size
    elif pl.clip.arc:
        thresh = REC_SLIDE_PX * size
    else:
        thresh = cc.DUET_SLIDE_PX * size

    trails = []
    for key, track in planted.items():
        if not track:
            continue
        # planted is sampled at 80 Hz; step by 4 -> exact 20 Hz (1 Minecraft tick = 0.05 s)
        samples = track[::4]
        if track[-1][0] > samples[-1][0] + 1e-6:
            samples = list(samples) + [track[-1]]

        runs = []
        cur_run = []
        prev = None
        for t, mid, low, _zspan in samples:
            floor_y = sc.floor(low[2])
            grounded = (low[1] - floor_y) < 1.0
            if sc.kind == 'water' and sc.water_at(low[2]):
                grounded = False
            if not grounded:
                if cur_run:
                    runs.append(cur_run)
                    cur_run = []
                prev = None
                continue
            sx = mid[0] * size
            sy = max(floor_y, low[1]) * size
            sz = mid[2] * size - (walk_speed or 0.0) * t
            sliding = 0
            if prev is not None:
                dt = t - prev[0]
                if dt > 1e-5:
                    step_per_tick = math.hypot(sx - prev[1], sz - prev[2]) * (0.05 / dt)
                    # For walk/arc clips, bearing contact matches clip_check (low_y < 0.25)
                    bearing = (low[1] - floor_y) < 0.25 and prev[3]
                    if (walk_speed is not None or pl.clip.arc):
                        sliding = 1 if (bearing and step_per_tick > thresh) else 0
                    else:
                        sliding = 1 if step_per_tick > thresh else 0
            cur_run.append([round(sx, 3), round(sy, 3), round(sz, 3), sliding])
            prev = (t, sx, sz, (low[1] - floor_y) < 0.25)
        if cur_run:
            runs.append(cur_run)

        for pts in runs:
            if len(pts) >= 2:
                trails.append({'label': str(key), 'pts': pts})
            elif len(pts) == 1 and len(runs) == 1:
                trails.append({'label': str(key), 'pts': pts})
    return trails


def _parse_clip_lines(animal, clip_name, pl, lines, hid_line=None, switch_results=()):
    """Parse human-readable clip_check output into (flags, structured_faults)."""
    flags = []
    faults = []

    # 1. hidden_at_rest
    if hid_line and 'FLAGGED' in hid_line:
        flags.append(hid_line.strip())
        bad_bones = [
            _normalize_bone(animal, m.group(1))
            for m in re.finditer(r'([\w]+)\s+[-0-9.]+\s+FLAGGED', hid_line)
        ]
        faults.append({
            't': 0.0,
            'kind': 'hidden_rest',
            'label': 'parts sticking out at rest: ' + ', '.join(bad_bones[:4]),
            'bones': bad_bones,
            'actor': 0,
            'window': 0.08,
        })

    # 2. Main check_clip lines
    in_ground_hits = False
    in_arc_feet = False
    in_walk_feet = False
    seen_turns = set()

    for line in lines:
        s = line.strip()
        if not s:
            continue

        # Section headers
        if s.startswith('inside the ground, the step or the bank (time, bone, px):'):
            in_ground_hits = True
            in_arc_feet = False
            in_walk_feet = False
            continue
        if in_ground_hits:
            m_row = re.match(r'^(\d+\.\d+)\s+(.+)$', s)
            if m_row and ':' in m_row.group(2):
                t = round(float(m_row.group(1)), 3)
                pairs = re.findall(r'([\w]+):([0-9.]+)', m_row.group(2))
                if pairs:
                    bones = [_normalize_bone(animal, b) for b, _ in pairs]
                    summary_str = ' '.join(f'{b}:{d}px' for b, d in pairs[:4])
                    flags.append(f'ground hit at {t:.2f}s: {summary_str}')
                    faults.append({
                        't': t,
                        'kind': 'ground',
                        'label': f'ground hit ({summary_str})',
                        'bones': bones,
                        'actor': 0,
                        'window': 0.08,
                    })
                continue
            in_ground_hits = False

        if s.startswith('planted feet in the world'):
            in_arc_feet = True
            in_walk_feet = False
            continue
        if s.startswith('planted feet: should slide back'):
            in_walk_feet = True
            in_arc_feet = False
            continue
        if not line.startswith('    '):
            in_arc_feet = False
            in_walk_feet = False

        # Planted feet hanging
        if s.startswith('planted feet hanging over the ground') and 'FLAGGED' in s:
            flags.append(s)
            body = s.split(':', 1)[1] if ':' in s else s
            body = body.split('FLAGGED', 1)[0]
            for m in re.finditer(r'(\w+)\s+([0-9.]+)\s+at\s+([0-9.]+)', body):
                key, dist_s, t_s = m.groups()
                bone = _normalize_bone(animal, key)
                faults.append({
                    't': round(float(t_s), 3),
                    'kind': 'foot_hang',
                    'label': f'foot {key} hanging {dist_s}px',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Arc turn feet
        if in_arc_feet and 'FLAGGED' in s:
            flags.append(s)
            foot_tok = s.split()[0]
            bone = _normalize_bone(animal, foot_tok)
            is_never = 'never down' in s
            faults.append({
                't': 0.0,
                'kind': 'foot_hang' if is_never else 'foot_slide',
                'label': f'foot {foot_tok} {"never down" if is_never else "sliding"}',
                'bones': [bone],
                'actor': 0,
                'window': 0.12,
            })
            continue

        # Walk planted feet
        if in_walk_feet and 'FLAGGED' in s:
            flags.append(s)
            foot_tok = s.split()[0]
            bone = _normalize_bone(animal, foot_tok)
            matched_any = False
            for m in re.finditer(r'(planted|lowest)\s+([0-9.]+)\s+px over the ground at\s+([0-9.]+)', s):
                kind_w, dist_s, t_s = m.groups()
                matched_any = True
                faults.append({
                    't': round(float(t_s), 3),
                    'kind': 'foot_hang',
                    'label': f'walk foot {foot_tok} {kind_w} {dist_s}px high',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            if not matched_any:
                faults.append({
                    't': 0.0,
                    'kind': 'foot_slide',
                    'label': f'walk foot {foot_tok} flagged',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.10,
                })
            continue

        # Knees/elbows or wing joints in body
        if (s.startswith('knees and elbows deeper into the body') or
                s.startswith('wing joints deeper into the body')) and 'FLAGGED' in s:
            flags.append(s)
            body = s.split(':', 1)[1] if ':' in s else s
            for m in re.finditer(r'([\w:]+)\s+([0-9.]+)\s+at\s+([0-9.]+)\s+FLAGGED', body):
                b_raw, d_s, t_s = m.groups()
                bone = _normalize_bone(animal, b_raw.split(':')[-1])
                faults.append({
                    't': round(float(t_s), 3),
                    'kind': 'body_clip',
                    'label': f'{bone} in body ({d_s}px)',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Wings crossing midline
        if s.startswith('wings crossing midline') and 'FLAGGED' in s:
            flags.append(s)
            m = re.search(r':\s*([\w]+)\s+([0-9.]+)\s+px past x=0 at\s+([0-9.]+)', s)
            if m:
                bone = _normalize_bone(animal, m.group(1))
                faults.append({
                    't': round(float(m.group(3)), 3),
                    'kind': 'body_clip',
                    'label': f'wing {bone} crosses midline ({m.group(2)}px)',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Jaw teeth through jaw
        if s.startswith('jaw least open:') and 'FLAGGED' in s:
            flags.append(s)
            m = re.search(r'jaw least open:\s*([-0-9.]+)\s*deg at\s+([0-9.]+)', s)
            jaw_bone = (animal.checks.get('jaw') or {}).get('bone', 'jaw')
            bone = _normalize_bone(animal, jaw_bone)
            faults.append({
                't': round(float(m.group(2)), 3) if m else 0.0,
                'kind': 'jaw',
                'label': f'jaw through teeth ({m.group(1)} deg)' if m else 'jaw through teeth',
                'bones': [bone],
                'actor': 0,
                'window': 0.08,
            })
            continue

        # Pops
        if s.startswith('pops (') and 'FLAGGED' in s:
            flags.append(s)
            body = s.split(':', 1)[1] if ':' in s else s
            for m in re.finditer(r'([\w]+)\s+([0-9.]+)\s+at\s+([0-9.]+)\s+\(round it', body):
                b_raw, d_s, t_s = m.groups()
                bone = _normalize_bone(animal, b_raw)
                faults.append({
                    't': round(float(t_s), 3),
                    'kind': 'pop',
                    'label': f'pop: {bone} ({d_s}px)',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Loop seam
        if s.startswith("the loop's seam") and 'FLAGGED' in s:
            flags.append(s)
            body = s.split(':', 1)[1].split('FLAGGED', 1)[0] if ':' in s else s
            items = re.findall(r'([\w]+)\s+([0-9.]+)', body)
            bones = [_normalize_bone(animal, b) for b, _ in items]
            first_lbl = f'{items[0][0]} {items[0][1]}px' if items else 'open'
            faults.append({
                't': 0.0,
                'kind': 'seam',
                'label': f'loop seam jump ({first_lbl})',
                'bones': bones,
                'actor': 0,
                'window': 0.08,
            })
            continue

        # Fastest joint turn
        if s.startswith('fastest joint turn,') and 'FLAGGED' in s:
            body = s.split(':', 1)[1] if ':' in s else s
            added = False
            for m in re.finditer(r'([\w]+)\s+([0-9.]+)\s+at\s+([0-9.]+)\s+FLAGGED', body):
                b_raw, d_s, t_s = m.groups()
                bone = _normalize_bone(animal, b_raw)
                t_val = round(float(t_s), 3)
                tkey = (bone, t_val)
                if tkey in seen_turns:
                    continue
                seen_turns.add(tkey)
                added = True
                faults.append({
                    't': t_val,
                    'kind': 'joint_snap',
                    'label': f'joint snap: {bone} ({d_s} deg/tick)',
                    'bones': [bone],
                    'actor': 0,
                    'window': 0.08,
                })
            if added:
                flags.append(s)
            continue

        # Fallback: any other line marked FLAGGED (e.g., sideways wave / wingbeat wave)
        if 'FLAGGED' in s:
            flags.append(s)
            faults.append({
                't': 0.0,
                'kind': 'wave' if ('wave' in s or 'wingtip' in s or 'swings' in s) else 'flag',
                'label': s.replace('FLAGGED', '').strip(' ;'),
                'bones': [],
                'actor': 0,
                'window': 0.10,
            })

    # 3. Switch results (when switches=True)
    for a_clip, b_clip, sw_lines, sw_flag, sw_phase in switch_results:
        if not sw_flag:
            continue
        msg = ' '.join(x.strip() for x in sw_lines)
        flags.append(f'switch {msg}')
        m_jump = re.search(r'blend jump\s+([0-9.]+)\s+px\s+\(([\w]+),\s*tick\s+(\d+)\)', msg)
        bones = [_normalize_bone(animal, m_jump.group(2))] if m_jump else []
        if a_clip == clip_name:
            t_val = round(float(sw_phase), 3) if sw_phase is not None else round(float(pl.length), 3)
        else:
            t_val = 0.0
        lbl = f'switch {a_clip}->{b_clip}' + (f' ({bones[0]} {m_jump.group(1)}px)' if m_jump else '')
        faults.append({
            't': min(max(0.0, t_val), round(float(pl.length), 3)),
            'kind': 'switch',
            'label': lbl,
            'bones': bones,
            'actor': 0,
            'window': 0.10,
        })

    return flags, _dedup_faults(faults)


# --- public diagnostics API -------------------------------------------------------------------------------------------
def extract_clip_diagnostics(animal_name, clip_name, model=None, switches=False):
    """Run clip_check in-process for one clip and return text, flags, structured faults, and foot_trails."""
    animal = animal_name if isinstance(animal_name, cc.Animal) else cc.Animal(animal_name, model=model)
    full_clip = cl.full_name(animal, clip_name)

    flagged_times = set()
    pl, planted, clip_lines = cc.check_clip(animal, full_clip, flagged_times)
    hid_line = cc.hidden_at_rest(animal)

    text_lines = [
        f'{animal.name} on model {animal.model_name}, clips of {animal.anim_stem} '
        f'(a model pixel {animal.px:.4f} blocks)'
    ]
    if hid_line:
        text_lines.append(hid_line)
    text_lines.extend(clip_lines)

    switch_results = []
    if switches:
        every = list(animal.data)
        ticks, source = animal.blend_ticks()
        todo = cc.pairs(animal, every)
        todo += [ab for ab in cc.gait_pairs(animal) if ab not in todo]
        todo += [ab for ab in cc.turn_pairs(animal) if ab not in todo]
        todo = [(a, b) for a, b in todo if a == full_clip or b == full_clip]
        text_lines.append(
            f"== clip changes (GeckoLib's blend: {ticks} ticks, from {source}; {len(todo)} changes)"
        )
        sw_bad = 0
        for a_clip, b_clip in todo:
            into, into_source = animal.blend_into(b_clip, a_clip)
            if into != ticks:
                text_lines.append(f'  (into {b_clip}: a blend of {into} ticks, from {into_source})')
            sw_lines, sw_flag, sw_phase = cc.check_switch(animal, a_clip, b_clip, into)
            text_lines.extend(sw_lines)
            sw_bad += int(bool(sw_flag))
            switch_results.append((a_clip, b_clip, sw_lines, sw_flag, sw_phase))
        text_lines.append(f'  {sw_bad} change(s) flagged')

    flags, faults = _parse_clip_lines(animal, full_clip, pl, clip_lines, hid_line=hid_line, switch_results=switch_results)
    foot_trails = _single_clip_foot_trails(animal, full_clip, pl, planted)

    text_lines.append(
        f'clip_check: {len(flags)} flag(s) on {full_clip}'
        + (f', {len(faults)} structured fault(s)' if faults else '')
    )
    return {
        'animal': animal.name,
        'clip': full_clip,
        'model': animal.model_name,
        'length': round(float(pl.length), 5),
        'text': '\n'.join(text_lines) + '\n',
        'flags': flags,
        'faults': faults,
        'foot_trails': foot_trails,
    }


def _duet_foot_trails_and_peaks(duet):
    """Sample stage-space ground foot trails for both duet partners and track each foot's peak slide timestamp."""
    same_species = duet.a.name == duet.b.name
    lbl_a = f'{duet.a.name}_a' if same_species else duet.a.name
    lbl_b = f'{duet.b.name}_b' if same_species else duet.b.name

    trails = []
    peak_slide_t = {}  # (role_idx, foot_bone) -> (max_slide, t)

    for role_idx, role, role_lbl, actor, size in (
        (0, 'a', lbl_a, duet.a, duet.sa),
        (1, 'b', lbl_b, duet.b, duet.sb),
    ):
        if not actor.feet:
            continue
        desc_map = {k: (fbone, cc.lab_descendants(actor.model, fbone)) for k, fbone in actor.feet.items()}
        series = {k: [] for k in actor.feet}

        for k in range(0, duet.ticks + 1):
            t = min(k / 20.0, duet.length)
            if role == 'b' and duet.consume_b and duet.consume_t is not None and t >= duet.consume_t - 1e-4:
                break
            posed, _, _ = duet.posed(role, t)
            for fkey, (_fbone, desc) in desc_map.items():
                pts = [p for bn, cs, _ in posed if bn in desc for p in cs]
                if not pts:
                    continue
                mx = sum(p[0] for p in pts) / len(pts)
                mz = sum(p[2] for p in pts) / len(pts)
                ly = min(p[1] for p in pts)
                series[fkey].append((t, mx, ly, mz))

        for fkey, (fbone, _desc) in desc_map.items():
            track = series[fkey]
            runs = []
            cur_run = []
            prev = None
            best_sl = (0.0, 0.0)

            for t, mx, ly, mz in track:
                grounded = ly < 0.5 * size
                bearing = ly < 0.25 * size
                if not grounded:
                    if cur_run:
                        runs.append(cur_run)
                        cur_run = []
                    prev = None
                    continue
                sliding = 0
                if prev is not None and bearing and prev[3]:
                    dist = math.hypot(mx - prev[1], mz - prev[2])
                    if dist > best_sl[0]:
                        best_sl = (dist, t)
                    if dist > cc.DUET_SLIDE_PX:
                        sliding = 1
                cur_run.append([round(mx, 3), round(max(0.0, ly), 3), round(mz, 3), sliding])
                prev = (t, mx, mz, bearing)

            if cur_run:
                runs.append(cur_run)

            peak_slide_t[(role_idx, fbone)] = best_sl
            for pts in runs:
                if len(pts) >= 2:
                    trails.append({'label': f'{role_lbl}:{fkey}', 'pts': pts})
                elif len(pts) == 1 and len(runs) == 1:
                    trails.append({'label': f'{role_lbl}:{fkey}', 'pts': pts})

    return trails, peak_slide_t


def _parse_duet_lines(duet, lines, peak_slide_t):
    """Parse check_duet output into (flags, structured_faults) with accurate actor indices and bone names."""
    flags = []
    faults = []
    in_seams = False

    def _actor_of(tag):
        return 0 if tag == 'A' else 1

    def _animal_of(tag):
        return duet.a if tag == 'A' else duet.b

    for line in lines:
        s = line.strip()
        if not s:
            continue

        if s.startswith('entry/exit seams') and 'FLAGGED' in s:
            in_seams = True
            flags.append(s)
            continue
        if in_seams:
            if line.startswith('    '):
                m_sm = re.match(r'^([AB]):([^->]+)->([^\s(]+)(.*)$', s)
                if m_sm:
                    tag, c0, c1, rest = m_sm.groups()
                    act_idx = _actor_of(tag)
                    act = _animal_of(tag)
                    duet_clip = duet.clip_a if act_idx == 0 else duet.clip_b
                    t_val = 0.0 if c1 == duet_clip else round(float(duet.length), 3)
                    m_jb = re.search(r'blend jump\s+([0-9.]+)\s+px\s+\(([\w]+),', rest)
                    bones = [_normalize_bone(act, m_jb.group(2))] if m_jb else []
                    faults.append({
                        't': t_val,
                        'kind': 'seam',
                        'label': f'{tag} seam {c0}->{c1}' + (f' ({bones[0]} {m_jb.group(1)}px)' if m_jb else ''),
                        'bones': bones,
                        'actor': act_idx,
                        'window': 0.10,
                    })
                continue
            in_seams = False

        # Body cutting / constriction / soft contact
        if (s.startswith('body cutting') or s.startswith('constriction wrap') or
                s.startswith('soft contact')) and 'FLAGGED' in s:
            flags.append(s)
            kind = ('body_cut' if s.startswith('body cutting')
                    else ('constrict' if s.startswith('constriction') else 'soft_contact'))
            m_tk = re.search(r'\(peak tick\s+(\d+)\)', s)
            t_val = round(min(int(m_tk.group(1)) / 20.0, duet.length), 3) if m_tk else 0.0
            overlaps = re.findall(r'([AB]):([\w]+)\s+in\s+([AB]):([\w]+)\s+([0-9.]+)', s)
            if overlaps:
                bones_by_actor = {0: [], 1: []}
                for t1, b1, t2, b2, _d in overlaps:
                    a1, a2 = _actor_of(t1), _actor_of(t2)
                    nb1 = _normalize_bone(_animal_of(t1), b1)
                    nb2 = _normalize_bone(_animal_of(t2), b2)
                    if nb1 not in bones_by_actor[a1]:
                        bones_by_actor[a1].append(nb1)
                    if nb2 not in bones_by_actor[a2]:
                        bones_by_actor[a2].append(nb2)
                t1, b1, t2, b2, d0 = overlaps[0]
                primary_actor = _actor_of(t1)
                faults.append({
                    't': t_val,
                    'kind': kind,
                    'label': f'{kind.replace("_", " ")}: {t1}:{b1} in {t2}:{b2} ({d0}px)',
                    'bones': bones_by_actor[primary_actor],
                    'actor': primary_actor,
                    'window': 0.08,
                })
            else:
                faults.append({
                    't': t_val,
                    'kind': kind,
                    'label': s.replace('FLAGGED', '').strip(),
                    'bones': [],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Contact beat air-boxing gap
        if re.match(r'^t=\s*[0-9.]+s\s+', s) and 'FLAGGED' in s:
            flags.append(s)
            m = re.match(
                r'^t=\s*([0-9.]+)s\s+(\S+)\s+A:([\w]+)\s*<->\s*B:([\w]+):\s*([+-]?[0-9.]+)\s*px',
                s,
            )
            if m:
                t_s, bname, ba, bb, gap_s = m.groups()
                faults.append({
                    't': round(float(t_s), 3),
                    'kind': 'contact_gap',
                    'label': f'air-box {bname}: A:{ba}<->B:{bb} ({gap_s}px)',
                    'bones': [_normalize_bone(duet.a, ba)],
                    'actor': 0,
                    'window': 0.08,
                })
            continue

        # Ground clearance (may flag A, B, or both on one line)
        if s.startswith('ground clearance:') and 'FLAGGED' in s:
            flags.append(s)
            for tag, act_idx, act in (('A', 0, duet.a), ('B', 1, duet.b)):
                m = re.search(rf'\b{tag}\s+([\w]+)\s+([0-9.]+)\s+px below at tick\s+(\d+)\s+FLAGGED', s)
                if m:
                    bone = _normalize_bone(act, m.group(1))
                    t_val = round(min(int(m.group(3)) / 20.0, duet.length), 3)
                    faults.append({
                        't': t_val,
                        'kind': 'ground',
                        'label': f'{tag} ground hit: {bone} ({m.group(2)}px)',
                        'bones': [bone],
                        'actor': act_idx,
                        'window': 0.08,
                    })
            continue

        # Arena reach
        if s.startswith('arena reach:') and 'FLAGGED' in s:
            flags.append(s)
            faults.append({
                't': 0.0,
                'kind': 'arena',
                'label': s.replace('FLAGGED', '').strip(),
                'bones': [],
                'actor': 0,
                'window': 0.12,
            })
            continue

        # Waterline
        if s.startswith('waterline') and 'FLAGGED' in s:
            flags.append(s)
            head_b = (duet.a.plan_data.get('head') or {}).get('bone', 'head') if isinstance(
                duet.a.plan_data.get('head'), dict) else 'head'
            faults.append({
                't': 0.0,
                'kind': 'waterline',
                'label': s.replace('FLAGGED', '').strip(),
                'bones': [_normalize_bone(duet.a, head_b)],
                'actor': 0,
                'window': 0.12,
            })
            continue

        # Planted feet slide
        m_ft = re.match(r'^planted feet\s+([AB])\s+\(.*\):\s*(.+)\s+FLAGGED$', s)
        if m_ft:
            flags.append(s)
            tag, body = m_ft.groups()
            act_idx = _actor_of(tag)
            act = _animal_of(tag)
            for m in re.finditer(r'([\w]+)\s+mid\s+([0-9.]+)', body):
                fn, mid_s = m.groups()
                bone = _normalize_bone(act, fn)
                _pk_d, pk_t = peak_slide_t.get((act_idx, bone), (0.0, 0.0))
                faults.append({
                    't': round(float(pk_t), 3),
                    'kind': 'foot_slide',
                    'label': f'{tag} foot slide: {bone} (mid {mid_s} px/tick)',
                    'bones': [bone],
                    'actor': act_idx,
                    'window': 0.10,
                })
            continue

        if 'FLAGGED' in s:
            flags.append(s)
            faults.append({
                't': 0.0,
                'kind': 'flag',
                'label': s.replace('FLAGGED', '').strip(),
                'bones': [],
                'actor': 0,
                'window': 0.10,
            })

    return flags, _dedup_faults(faults)


def extract_duet_diagnostics(animal_name, duet_name):
    """Run clip_check duet check in-process and return text, flags, structured faults, and dual-partner foot_trails."""
    animal = animal_name if isinstance(animal_name, cc.Animal) else cc.Animal(animal_name)
    duets = animal.plan_data.get('duets') or {}
    spec = duets.get(duet_name)
    if not isinstance(spec, dict):
        avail = [k for k in duets if isinstance(duets[k], dict)]
        raise SystemExit(f'the plan of {animal.name} lists no duet "{duet_name}" '
                         f'(available: {", ".join(avail) or "none"})')

    lines, n_flags, duet = cc.check_duet(animal, duet_name, spec, step=1)
    foot_trails, peak_slide_t = _duet_foot_trails_and_peaks(duet)
    flags, faults = _parse_duet_lines(duet, lines, peak_slide_t)

    text_lines = list(lines) + [f'  {n_flags} flagged']
    return {
        'animal': animal.name,
        'partner': duet.b.name,
        'duet': duet_name,
        'clip_a': duet.clip_a,
        'clip_b': duet.clip_b,
        'length': round(float(duet.length), 5),
        'text': '\n'.join(text_lines) + '\n',
        'flags': flags,
        'faults': faults,
        'foot_trails': foot_trails,
        'clip_check_flag_count': int(n_flags),
    }


# --- orchestrator -----------------------------------------------------------------------------------------------------
def _serialize_feel(m, r):
    return {
        'label': m.label,
        'length': round(float(m.length), 4),
        'moving_parts': len(m.at),
        'unison': round(float(r['unison']), 4) if r['unison'] is not None else None,
        'falls': [
            {
                'start_s': round(a / fr.RATE, 3),
                'end_s': round(b / fr.RATE, 3),
                'duration_s': round((b - a) / fr.RATE, 3),
                'height_blocks': round(high / 16.0, 3),
                'fastest_at': round(float(peak), 3),
            }
            for a, b, high, peak in r['falls']
        ],
        'frozen_s': round(float(r['frozen']), 3),
        'frozen_at_s': round(float(r['frozen_at']), 3),
    }


def _print_summary_table(report):
    mode = report['mode']
    subject = f"{report['animal']} --duet {report['duet']}" if mode == 'duet' else f"{report['animal']} {report['clip']}"
    sm = report['summary']
    unison_s = f"{sm['unison']:.2f}" if sm['unison'] is not None else 'n/a'
    fall_s = f"{sm['fall']:.2f}" if sm['fall'] is not None else 'none'
    frozen_s = f"{sm['frozen']:.2f}s" if sm['frozen'] is not None else '0.00s'

    print('=' * 74)
    print(f"CRITIC PACK | {subject}  ({report['length']:.2f} s)")
    print('=' * 74)
    print(f"  Flags:       {sm['flags']}   (structured faults: {len(report['faults'])}, foot trails: {report['foot_trail_count']})")
    print(f"  Feel:        unison={unison_s}   fall_peak={fall_s}   frozen={frozen_s}")
    if len(report['feel']) > 1:
        for item in report['feel']:
            u = f"{item['unison']:.2f}" if item['unison'] is not None else 'n/a'
            fp = f"{item['falls'][0]['fastest_at']:.2f}" if item['falls'] else 'none'
            print(f"    - {item['label']:28s} unison={u}  fall_peak={fp}  frozen={item['frozen_s']:.2f}s")
    if report['flags']:
        print('  Flagged:')
        for fl in report['flags'][:8]:
            print(f'    * {fl}')
        if len(report['flags']) > 8:
            print(f"    ... and {len(report['flags']) - 8} more (see clip_check.txt)")
    else:
        print('  Flagged:     none (clean)')
    print('  Outputs:')
    for key, fpath in report['files'].items():
        p = Path(fpath)
        kb = (p.stat().st_size / 1024.0) if p.exists() else 0.0
        print(f'    {key:18s} {p.name:24s} ({kb:7.1f} KB)  {p}')
    print('=' * 74)


def build_critic_pack(
    animal_name,
    clip_name=None,
    *,
    duet_name=None,
    out_dir=None,
    model=None,
    close_bone=None,
    sound=None,
    ref=None,
    cycle=None,
    views=('hero', 'side'),
    slow=3.0,
    fps=24,
    switches=False,
    make_video=True,
    use_browser=True,
):
    """Build a complete animation critique bundle into out_dir and return the machine-readable report dict."""
    is_duet = bool(duet_name)
    if not is_duet and not clip_name:
        raise ValueError('build_critic_pack requires either clip_name or duet_name')

    views = tuple(views) if views else ('hero', 'side')
    animal = cc.Animal(animal_name, model=model if not is_duet else None)

    if is_duet:
        full_clip = None
        tag = f'critic_duet_{duet_name}'
    else:
        full_clip = cl.full_name(animal, clip_name)
        safe_clip = re.sub(r'[^A-Za-z0-9._-]+', '_', full_clip)
        tag = f'critic_{safe_clip}'

    out_path = Path(out_dir) if out_dir else (Path(cc.PROJECT) / 'references' / 'anim_lab' / animal.name / tag)
    out_path.mkdir(parents=True, exist_ok=True)
    files = {}

    # 1. clip_check.txt (+ structured faults & foot_trails)
    if is_duet:
        diag = extract_duet_diagnostics(animal, duet_name)
    else:
        diag = extract_clip_diagnostics(animal, full_clip, model=model, switches=switches)

    cc_path = out_path / 'clip_check.txt'
    cc_path.write_text(diag['text'], encoding='utf-8')
    files['clip_check'] = str(cc_path.resolve())

    # 2. feel_report.txt + 3. rhythm.png
    motions = fr.duet_motions(animal, duet_name) if is_duet else [fr.clip_motion(animal, full_clip)]
    feel_lines = []
    feel_items = []
    raw_feels = []
    for m in motions:
        r = fr.measure(m)
        raw_feels.append(r)
        feel_lines.extend(fr.lines_of(m, r))
        feel_items.append(_serialize_feel(m, r))

    feel_path = out_path / 'feel_report.txt'
    feel_path.write_text('\n'.join(feel_lines) + '\n', encoding='utf-8')
    files['feel_report'] = str(feel_path.resolve())

    rhythm_path = out_path / 'rhythm.png'
    fr.rhythm(motions, str(rhythm_path))
    files['rhythm'] = str(rhythm_path.resolve())

    # Summary badge metrics (formatted without double-rounding so they match feel_report.txt)
    primary_raw = raw_feels[0] if raw_feels else {}
    summary_unison = float(f"{primary_raw['unison']:.2f}") if primary_raw.get('unison') is not None else None
    summary_fall = None
    for rf in raw_feels:
        if rf.get('falls'):
            summary_fall = float(f"{rf['falls'][0][3]:.2f}")
            break
    summary_frozen = float(f"{max((rf.get('frozen', 0.0) for rf in raw_feels), default=0.0):.2f}")
    summary_badge = {
        'flags': len(diag['flags']),
        'unison': summary_unison,
        'fall': summary_fall,
        'frozen': summary_frozen,
    }

    # 4. review.html (interactive 3D viewer with beats, faults, foot_trails, and summary badge)
    duet_obj = None
    close_targets = None
    if is_duet:
        duet_obj, actors = cl.duet_actors(animal, duet_name)
        scene_data = cl._sample_scene(actors, fps=int(fps), follow=False)
        beats = review_html.beats_from_duet(duet_obj, actors)
        ch_name = duet_name
        title = f'Critic Pack: {animal.name} ({duet_name})'
        length = float(duet_obj.length)
    else:
        actor = cl.Actor(animal, [(full_clip, 1.0)], model=model)
        actors = [actor]
        scene_data = cl._sample_scene(actors, fps=int(fps), follow=0)
        beats = None
        ch_name = f'{animal.name}:{full_clip}'
        title = f'Critic Pack: {animal.name} ({full_clip})'
        length = float(actor.length)
        picked_bone = _pick_close_bone(actor, animal, explicit=close_bone)
        try:
            mid_t = length * 0.5
            c0, r0, yaw0 = actor.bone_frame(picked_bone, mid_t)
            close_targets = [{
                'name': picked_bone,
                't': round(mid_t, 4),
                'at': [round(v, 4) for v in c0],
                'radius': round(max(r0, 5.5), 4),
                'yaw': round(yaw0, 3),
            }]
        except KeyError:
            close_targets = None

    chapter = review_html.chapter_from_scene(ch_name, scene_data, beats=beats, close_targets=close_targets)
    chapter['faults'] = diag['faults']
    chapter['foot_trails'] = diag['foot_trails']
    chapter['summary'] = summary_badge

    review_path = out_path / 'review.html'
    review_html.write_review_html(
        review_path,
        [chapter],
        title=title,
        default_view=views[0] if views else 'hero',
    )
    files['review_html'] = str(review_path.resolve())

    # 5. Browser renders (silhouette_black.png, close_contacts.png, optional preview.mp4)
    if use_browser:
        follow = False if is_duet else 0
        sil_times = [length * k / 7.0 for k in range(8)] if length > 1e-6 else [0.0]
        sil_path = out_path / 'silhouette_black.png'
        cl.sheet(
            actors,
            sil_times,
            views=views,
            out=str(sil_path),
            plain=True,
            black=True,
            follow=follow,
        )
        files['silhouette_black'] = str(sil_path.resolve())

        close_path = out_path / 'close_contacts.png'
        if is_duet:
            has_beats = bool(duet_obj.spec.get('beats'))
            bone_arg = close_bone if close_bone else ('beats' if has_beats else _pick_close_bone(actors[0], animal))
            cl.close_look(
                actors,
                bone=bone_arg,
                views=('side', 'other', 'under'),
                out=str(close_path),
                duet_obj=duet_obj,
            )
        else:
            bone_arg = _pick_close_bone(actors[0], animal, explicit=close_bone)
            cl.close_look(
                actors,
                bone=bone_arg,
                views=('side', 'other', 'under'),
                out=str(close_path),
            )
        files['close_contacts'] = str(close_path.resolve())

        if make_video:
            vid_path = out_path / 'preview.mp4'
            cl.video(
                actors,
                views=views,
                out=str(vid_path),
                slow=float(slow),
                name=ch_name,
                follow=follow,
                sound=sound,
                ref=ref,
                cycle=cycle,
                duet_obj=duet_obj,
            )
            files['preview_mp4'] = str(vid_path.resolve())

    # 6. report.json
    report = {
        'mode': 'duet' if is_duet else 'clip',
        'animal': animal.name,
        'model': animal.model_name,
        'clip': full_clip,
        'duet': duet_name if is_duet else None,
        'length': round(length, 5),
        'summary': summary_badge,
        'flags': diag['flags'],
        'faults': diag['faults'],
        'foot_trail_count': len(diag['foot_trails']),
        'foot_trails': diag['foot_trails'],
        'feel': feel_items,
        'files': files,
    }
    report_path = out_path / 'report.json'
    files['report_json'] = str(report_path.resolve())
    report_path.write_text(json.dumps(report, indent=2), encoding='utf-8')

    _print_summary_table(report)
    return report


# --- CLI --------------------------------------------------------------------------------------------------------------
def _parse_cli(argv):
    bool_flags = {'--no-video', '--no-browser', '--switches'}
    pos, opt, i = [], {}, 0
    while i < len(argv):
        tok = argv[i]
        if tok in ('-h', '--help'):
            opt['help'] = True
            i += 1
        elif tok in bool_flags:
            opt[tok[2:].replace('-', '_')] = True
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


def main(argv):
    pos, opt = _parse_cli(argv)
    if opt.get('help') or not pos and 'duet' not in opt:
        print(__doc__)
        return 0

    duet_name = opt.get('duet')
    animal_name = None
    clip_name = None

    if duet_name and ':' in duet_name and not pos:
        animal_name, duet_name = duet_name.split(':', 1)
    elif duet_name:
        if not pos:
            raise SystemExit('critic_pack requires <animal> with --duet <duet_name>')
        animal_name = pos[0]
    else:
        if len(pos) < 2:
            raise SystemExit('critic_pack requires <animal> <clip> (or <animal> --duet <duet_name>)')
        animal_name, clip_name = pos[0], pos[1]

    views = tuple(v.strip() for v in opt.get('views', 'hero,side').split(',') if v.strip())
    slow = float(opt.get('slow', 3.0))
    fps = int(opt.get('fps', 24))
    cycle = opt.get('cycle')
    if cycle is not None:
        parts = [float(v) for v in cycle.split(',')]
        if len(parts) != 2:
            raise SystemExit('--cycle requires two comma-separated seconds: <s0,s1>')
        cycle = (parts[0], parts[1])

    report = build_critic_pack(
        animal_name,
        clip_name,
        duet_name=duet_name,
        out_dir=opt.get('out'),
        model=opt.get('model'),
        close_bone=opt.get('close'),
        sound=opt.get('sound'),
        ref=opt.get('ref'),
        cycle=cycle,
        views=views,
        slow=slow,
        fps=fps,
        switches=bool(opt.get('switches', False)),
        make_video=not bool(opt.get('no_video', False)),
        use_browser=not bool(opt.get('no_browser', False)),
    )
    return 2 if report['summary']['flags'] else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
