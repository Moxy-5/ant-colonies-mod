"""How animals really turn, start and stop in the game, from a film's recordings (the Motion Studio, phase 3 part C
step 4, 2026-11-28; docs/plans/motion-studio-phase3.md, "Step 4: the deciding rule", written before any number was
read). Reads every body.jsonl.gz and body_*.jsonl.gz a film wrote with "record on 1 all" and, for each animal whose body
plan has gaits, reports:

  turns    each run of ticks where the drawn body's heading changes 2 degrees a tick or more (one quieter tick inside
           allowed), 20 degrees or more in all: its ticks, its length in strides of the gait clip it is in (a stride: one
           loop of that clip at the play speed it played), its angle, top rate, speed, and its planted feet's slide (the
           one feet rule, tools/recording.py: model pixels a tick at the animal's drawn size) against the same gait's
           straight going
  rates    how fast the heading turns while moving, as a spread (degrees a tick), and turns every 10 s of moving
  curving  each clip's planted feet while the heading turns 0.5 to 2 degrees a tick (a steered curve: no turn by the
           rule above, nor straight going; step 5 part 3, 2026-11-28, the gentle turns the game now steers)
  path     the corners of the way it went (the heading of its travel, not its body): each corner's angle and the ticks
           from one corner to the next (the game's routes turn at block corners: a turn too short for a clip to show)
  starts   from standing (under 0.01 blocks a tick) to 90% of the top speed that follows; stops the other way: ticks,
           strides of the gait at the top speed, the planted feet's slide in them

    python tools/turn_report.py <scene folder> [<scene folder> ...] [--animal <name>]
    e.g. python tools/turn_report.py run-film/screenshots/turn_lioness run-film/screenshots/lion_hunt

The game is the one truth: headings, speeds and feet are measured from where each animal was drawn, a game tick apart
(the first picture of each client tick, its game tick from the scene's one line of moments, recording.line_up, as the
replay page), each change divided by the time between the two pictures (their clocks: the drawn time creeps and jumps
back; R12-81), never across ticks not recorded. Writes turn_report.txt in each folder too.
"""
import glob
import json
import math
import os
import statistics
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import anim_lab as lab            # noqa: E402
import recording                  # noqa: E402
from pair_report import plan_of   # noqa: E402

TURN_RATE = 2.0       # degrees a tick: the heading changing this fast or more is turning
TURN_MIN = 20.0       # degrees: a run turning less in all is steering, not a turn
STRAIGHT = 0.5        # degrees a tick: under this the heading holds (straight going, for the feet's own drift)
STILL = 0.01          # blocks a tick: under this it stands
TOP_SHARE = 0.9       # a start ends (a stop begins) at this share of the top speed
TOP_LOOK = 60         # ticks looked ahead (a start) or back (a stop) for the top speed
JUMP = 1.0            # blocks a tick: a move this big is a teleport (the bench's "tp"), not a step
MOVED_ACROSS = 0.05   # blocks: an animal drawn this far from where it was before ticks not recorded moved meanwhile
AFTER_JUMP = 10       # ticks after a teleport not judged: the drawing catches up with the server there (the bench's tp
                      # in a stepped game: the lioness drawn sliding 1.4 blocks in 3 ticks, 6 ticks after it)
VISIBLE_PX = 0.5      # px a tick: the plan's "visible" slide (and at least twice the straight going's)


def wrap(a):
    return (a + 180.0) % 360.0 - 180.0


def median(xs):
    return statistics.median(xs) if xs else None


def spread(xs):
    """'middle (lowest to highest), n' of a list, or '-'."""
    if not xs:
        return '-'
    xs = sorted(xs)
    q = lambda f: xs[min(len(xs) - 1, int(f * (len(xs) - 1) + 0.5))]
    return f'{q(0.5):.2f} (quarter {q(0.25):.2f} to {q(0.75):.2f}, top {xs[-1]:.2f}), n={len(xs)}'


def num(x, f='{:.2f}'):
    return '-' if x is None else f.format(x)


class Clips:
    """The animal's clip lengths (seconds), from its animation file."""

    def __init__(self, plan):
        self.length = {}
        try:
            stem = plan.get('checks', {}).get('animations', plan['model'])
            with open(lab.model_file(stem, 'animations', 'entity', f'{stem}.animation.json'), encoding='utf-8') as f:
                for name, a in json.load(f)['animations'].items():
                    self.length[name] = float(a.get('animation_length', 0) or 0)
        except (KeyError, OSError, ValueError):
            pass

    def stride(self, clip, play):
        """One loop of the clip at this play speed, in game ticks, or None."""
        n = self.length.get(clip)
        if not n or not play or play <= 0:
            return None
        return n * 20.0 / play


class Animal:
    def __init__(self, path):
        header, moments, blocks, _, trouble = recording.read(path)
        if trouble:
            print(f'{os.path.basename(path)}: {trouble}', file=sys.stderr)
        self.file = os.path.basename(path)
        self.header = header
        self.name = header.get('name') or self.file
        self.entity = header.get('entity', '?')
        self.plan = plan_of(self.entity)
        self.frames = [m for m in moments if 'ft' in m and 'pos' in m]
        self.blocks = blocks
        self.clips = Clips(self.plan)
        gaits = self.plan.get('gaits') or {}
        # (the order's gaits, then those used by name: the lioness's stalk)
        self.gaits = list(gaits.get('order', [])) + [g for g in gaits if g not in ('order', 'about') and g not in gaits.get('order', [])]
        # a turn clip is its gait walked round a curve (the Motion Studio phase 3, part C step 5): counted as its gait
        self.turn_of = {clip: gait for gait, g in (self.plan.get('turns') or {}).items() if isinstance(g, dict)
                        for side in ('left', 'right') for clip in g.get(side, {})}

    def keys(self):
        """Each moment's clock (recording.clock): the scene's line of moments is laid from every animal's (line_up)."""
        return [recording.clock(f) for f in self.frames]

    def judge(self, ground, ticks, since):
        """Each client tick's row (its earliest picture, as the scene's line has it): tick (the game tick the scene's
        line gives that picture, recording.line_up's, as tools/replay.py), clock (its time in ticks, recording.clock),
        pos, yaw, body clip, play, feet (slide of each planted foot, None lifted). ticks and since: each moment's game
        tick and clock since the scene's last gap, from the scene's line_up.

        R12-81 (2026-11-28): rows were one a raw game tick "ft" (read live off the server while the client draws, so
        noisy; pictures stepped several ticks apart shared one) and a row's speed was the change from the row before,
        not divided by the time between them, while the drawn time creeps 0.02 a tick and jumps back: rows 0.04 to 2.9
        ticks apart read as one."""
        frames = self.frames
        keys = self.keys()
        feet = recording.feet(self.header, frames, recording.plan_legs(self.plan), ground, keys, since)
        self.px = recording.model_px(self.header, frames)
        first = {}
        for j, k in enumerate(keys):
            whole = math.floor(k + 1e-6)                       # (the client's tick, as line_up counts it)
            if whole not in first or k < keys[first[whole]]:
                first[whole] = j
        rows = []
        for whole in sorted(first):
            j = first[whole]
            f = frames[j]
            body = (f.get('clips', {}).get('body') or '- -').split(' ')
            play = (f.get('play', {}).get('body') or [None])[0]
            planted = []
            for foot in feet:
                if foot['state'][j] in (recording.DOWN, recording.SLIDING) and foot['slide'][j] is not None:
                    planted.append(foot['slide'][j])
            rows.append(dict(t=ticks[j], clock=keys[j], pos=f['pos'], yaw=f['yaw'], clip=self.turn_of.get(body[0], body[0]),
                             turn_clip=body[0] in self.turn_of,
                             easing=len(body) > 1 and body[1] == 'transitioning', play=play, planted=planted,
                             sliding=sum(1 for s in planted if s > recording.SLIDE_PX)))
        self.rows = rows
        return rows


def runs_of(rows):
    """Lists of rows a game tick apart with no teleport between (each a stretch the game was recorded through). A
    stretch's first ticks after ticks not recorded while it moved (recording.CATCH_UP) or after a teleport (AFTER_JUMP)
    have no speed or rate: the game eases the animal on to where the server has it there, which is no step of its own.
    Each row's speed (blocks a tick) and rate (degrees a tick) are its change from the row before divided by the time
    between their pictures (their clocks; R12-81, as recording.feet and tools/pace_report.py do); turn is the degrees
    turned between them, which a turn's angle adds up. Two pictures under a quarter tick apart (recording.MIN_DT)
    give none: the drawing's noise over a tiny time reads as a fast move."""
    out, cur, skips, skip = [], [], [], 0
    for r in rows:
        across = math.hypot(r['pos'][0] - cur[-1]['pos'][0], r['pos'][2] - cur[-1]['pos'][2]) if cur else 0.0
        jumped = across > JUMP
        if cur and (r['t'] - cur[-1]['t'] != 1 or jumped):
            out.append(cur)
            skips.append(skip)
            cur = []
            # (an animal that stood through the ticks not recorded has nothing to catch up: its start right after
            # them is its own, as the bench's starts after a "step")
            skip = AFTER_JUMP if jumped else recording.CATCH_UP if across > MOVED_ACROSS else 0
        cur.append(r)
    if cur:
        out.append(cur)
        skips.append(skip)
    for run, skip in zip(out, skips):
        for i, r in enumerate(run):
            dt = r['clock'] - run[i - 1]['clock'] if i else 0.0
            if i == 0 or i <= skip or dt < recording.MIN_DT:
                r['rate'], r['turn'], r['speed'], r['travel'], r['dt'] = None, None, None, None, None
                continue
            p = run[i - 1]
            r['dt'] = dt
            r['turn'] = wrap(r['yaw'] - p['yaw'])
            r['rate'] = r['turn'] / dt
            dx, dz = r['pos'][0] - p['pos'][0], r['pos'][2] - p['pos'][2]
            r['speed'] = math.hypot(dx, dz) / dt
            r['travel'] = math.degrees(math.atan2(-dx, dz)) if r['speed'] > STILL else None   # Minecraft's yaw
    return out


def gait_of(rows, gaits):
    """The gait clip most played in these rows (one of the plan's gaits), or the most played clip."""
    count = {}
    for r in rows:
        count[r['clip']] = count.get(r['clip'], 0) + 1
    if not count:
        return None
    in_gaits = {c: n for c, n in count.items() if c in gaits}
    pool = in_gaits or count
    return max(pool, key=pool.get)


def find_turns(run, rate_of, angle_of):
    """Runs of ticks turning one way at TURN_RATE or more a tick (rate_of; one quieter tick inside allowed), TURN_MIN
    or more in all (angle_of: the degrees each row turned since the one before)."""
    turns = []
    i, n = 1, len(run)
    while i < n:
        r = rate_of(run[i])
        if r is None or abs(r) < TURN_RATE:
            i += 1
            continue
        sign = 1 if r > 0 else -1
        j = i
        while j + 1 < n:
            nxt = rate_of(run[j + 1])
            if nxt is not None and nxt * sign >= TURN_RATE:
                j += 1
                continue
            after = rate_of(run[j + 2]) if j + 2 < n else None
            if after is not None and after * sign >= TURN_RATE and (nxt or 0) * sign >= 0:
                j += 2                              # one quieter tick inside the turn
                continue
            break
        part = run[i:j + 1]
        angle = sum(angle_of(x) or 0.0 for x in part)
        if abs(angle) >= TURN_MIN and len(part) >= 2:
            turns.append(part)
        i = j + 1
    return turns


def report_animal(a, say):
    rows = a.rows
    runs = runs_of(rows)
    for run in runs:                                    # the travel heading's change a tick (the path's corners)
        last = None
        for r in run:
            r['tturn'] = None if r['travel'] is None or last is None else wrap(r['travel'] - last[0])
            r['trate'] = None if r['tturn'] is None else r['tturn'] / (r['clock'] - last[1])
            if r['travel'] is not None:
                last = (r['travel'], r['clock'])
    moving = [r for run in runs for r in run if r['speed'] is not None and r['speed'] > STILL]
    say(f'\n{a.name} ({a.entity}): {len(rows)} ticks recorded in {len(runs)} stretches, {len(moving)} of them moving; '
        f'a model pixel {a.px * 16:.3f} of a block / 16')
    if not moving:
        return None
    seconds_moving = len(moving) / 20.0

    # the heading's rate while moving, by gait
    say('  rates: the body\'s heading while moving, degrees a tick (middle, quarters, top), by the clip it plays')
    by_clip = {}
    for r in moving:
        if r['rate'] is not None:
            by_clip.setdefault(r['clip'], []).append(abs(r['rate']))
    for clip, xs in sorted(by_clip.items(), key=lambda kv: -len(kv[1])):
        say(f'    {clip:12s} {spread(xs)}')

    # straight going: each gait's planted feet when the heading holds
    straight = {}
    for r in moving:
        if r['rate'] is not None and abs(r['rate']) < STRAIGHT and not r['easing']:
            straight.setdefault(r['clip'], []).extend(r['planted'])
    say('  straight going (the heading holding under 0.5 degrees a tick): planted feet\'s slide, px a tick')
    for clip, xs in sorted(straight.items(), key=lambda kv: -len(kv[1])):
        say(f'    {clip:12s} {spread(xs)}')
    # curving: a steered curve's planted feet (step 5 part 3: the heading turning, but slower than a turn)
    curving = {}
    for r in moving:
        if r['rate'] is not None and STRAIGHT <= abs(r['rate']) < TURN_RATE and not r['easing']:
            curving.setdefault(r['clip'], []).extend(r['planted'])
    say(f"  curving (the heading turning {STRAIGHT:g} to {TURN_RATE:g} degrees a tick): planted feet's slide, px a tick")
    for clip, xs in sorted(curving.items(), key=lambda kv: -len(kv[1])):
        say(f'    {clip:12s} {spread(xs)}')

    # turns
    turns = []
    for run in runs:
        turns += find_turns(run, lambda r: r['rate'] if r['speed'] is not None and r['speed'] > STILL else None,
                            lambda r: r['turn'])
    standing_turns = []
    for run in runs:
        standing_turns += find_turns(run, lambda r: r['rate'] if r['speed'] is not None and r['speed'] <= STILL else None,
                                     lambda r: r['turn'])
    say(f'  turns while moving: {len(turns)} ({len(turns) / seconds_moving * 10:.1f} every 10 s of moving); '
        f'turns standing: {len(standing_turns)}')
    found = []
    other = 0
    for part in turns:
        gait = gait_of(part, a.gaits)
        if gait not in a.gaits:
            other += 1                                     # (a posture's placed turn, lying down at a kill: not a gait's)
            continue
        plays = [r['play'] for r in part if r['clip'] == gait and r['play']]
        stride = a.clips.stride(gait, median(plays))
        angle = sum(r['turn'] for r in part)
        slides = [s for r in part for s in r['planted']]
        sliding = sum(r['sliding'] for r in part)
        speed = median([r['speed'] for r in part])
        as_clip = sum(1 for r in part if r.get('turn_clip'))
        found.append(dict(t=part[0]['t'], ticks=len(part), gait=gait, stride=stride, as_clip=as_clip,
                          strides=(len(part) / stride) if stride else None, angle=angle,
                          top=max(abs(r['rate']) for r in part), speed=speed,
                          slide=median(slides), slide_top=max(slides) if slides else None, sliding=sliding,
                          planted=len(slides)))
        say(f'    tick {part[0]["t"]:6d}: {len(part):3d} ticks = {num(found[-1]["strides"])} strides of {gait} '
            f'(a stride {num(stride, "{:.1f}")} ticks), {angle:+7.1f} degrees, top {found[-1]["top"]:.1f} a tick, '
            f'speed {speed:.3f} blocks a tick; planted feet slide {num(found[-1]["slide"])} px a tick '
            f'(top {num(found[-1]["slide_top"])}), {sliding} foot-ticks sliding of {len(slides)} planted'
            + (f'; {as_clip} ticks in its turn clips' if getattr(a, 'turn_of', None) else ''))

    # the path's corners (the travel heading, not the body)
    corners = []
    for run in runs:
        corners += [(run, c) for c in find_turns(run, lambda r: r.get('trate'), lambda r: r.get('tturn'))]
    if other:
        say(f'    (and {other} in clips that are not gaits, left out: a placed turn of a posture)')
    say(f'  path corners (the heading of its travel turning 20 degrees or more): {len(corners)}')
    gaps = []
    prev_end = None
    for run, c in corners:
        angle = sum(r['tturn'] for r in c)
        gap = None if prev_end is None or prev_end[0] is not run else c[0]['t'] - prev_end[1]
        if gap is not None:
            gaps.append(gap)
        prev_end = (run, c[-1]['t'])
        say(f'    tick {c[0]["t"]:6d}: {angle:+7.1f} degrees over {len(c)} ticks'
            + ('' if gap is None else f', {gap} ticks after the corner before'))
    if gaps:
        say(f'    ticks from one corner to the next: {spread(gaps)}')

    # starts and stops
    starts, stops = [], []
    for run in runs:
        # (a stretch's first tick has no speed: the ticks before it were not recorded, so it is neither standing nor
        # moving, and nothing is judged across it)
        sp = [r['speed'] for r in run]
        n = len(run)
        for i in range(2, n):
            if sp[i - 1] is None or sp[i] is None:
                continue
            if sp[i - 1] <= STILL < sp[i]:                     # leaves standing at i
                # (looked at only up to its next stand: one start, one stop, never two over the same ticks)
                still = next((k for k in range(i, min(n, i + TOP_LOOK)) if sp[k] is None or sp[k] <= STILL), min(n, i + TOP_LOOK))
                top = max(sp[i:still])
                end = next((k for k in range(i, still) if sp[k] >= TOP_SHARE * top), None)
                if end is not None and top > 2 * STILL:
                    starts.append((run, i - 1, end, top))
            if sp[i - 1] > STILL >= sp[i]:                     # comes to a stand at i
                still = next((k for k in range(i - 1, max(1, i - TOP_LOOK) - 1, -1) if sp[k] is None or sp[k] <= STILL),
                             max(1, i - TOP_LOOK) - 1)
                back = sp[still + 1:i]
                top = max(back) if back else 0.0
                begin = next((k for k in range(i - 1, still, -1) if sp[k] >= TOP_SHARE * top), None)
                if begin is not None and top > 2 * STILL:
                    stops.append((run, begin, i, top))
    out = dict(turns=found, starts=[], stops=[], rates=by_clip, straight=straight, curving=curving, corners=gaps,
               per10s=len(turns) / seconds_moving * 10)
    for label, items, key in (('starts', starts, 'starts'), ('stops', stops, 'stops')):
        say(f'  {label} (standing is under {STILL} blocks a tick; to or from {int(TOP_SHARE * 100)}% of the top speed), '
            f'gaits only:')
        left = []
        for run, i, j, top in items:
            part = run[i:j + 1]
            at_top = part[-1] if label == 'starts' else part[0]
            gait = at_top['clip']
            if gait not in a.gaits:
                # (its top speed in a clip that is not a gait: a strike's lunge (the cow's charge_headbutt), a takedown
                # (the elder's takedown_pin), a posture placed: a move of its own, not a gait's start or stop; R12-82,
                # 2026-11-28: they were counted as the gait most played round them)
                left.append(f'{part[0]["t"]} {gait}')
                continue
            stride = a.clips.stride(gait, at_top['play'])
            slides = [s for r in part for s in r['planted']]
            sliding = sum(r['sliding'] for r in part)
            ticks = len(part) - 1
            clips = []
            for r in part:
                if not clips or clips[-1] != r['clip']:
                    clips.append(r['clip'])
            out[key].append(dict(t=part[0]['t'], ticks=ticks, gait=gait, top=top, stride=stride,
                                 strides=(ticks / stride) if stride else None, slide=median(slides),
                                 slide_top=max(slides) if slides else None, sliding=sliding, planted=len(slides)))
            say(f'    tick {part[0]["t"]:6d}: {ticks:3d} ticks = {num(out[key][-1]["strides"])} strides of {gait} '
                f'(a stride {num(stride, "{:.1f}")} ticks), top {top:.3f} blocks a tick; clips {" > ".join(clips)}; '
                f'planted feet slide {num(out[key][-1]["slide"])} px a tick (top {num(out[key][-1]["slide_top"])}), '
                f'{sliding} foot-ticks sliding of {len(slides)} planted')
        if left:
            say(f'    (and {len(left)} at their top speed in clips that are not gaits, left out: {", ".join(left)})')
    return out


def summary(results, say):
    """Each animal and gait: the typical turn, start and stop against the plan's rule."""
    say('\nSummary (the plan\'s rule: a typical turn of a stride or more, feet visible over 0.5 px a tick and twice the '
        'straight going\'s; starts and stops under half a stride)')
    for name, r in results:
        say(f'  {name}:')
        by_gait = {}
        for t in r['turns']:
            by_gait.setdefault(t['gait'], []).append(t)
        for gait, ts in by_gait.items():
            strides = [t['strides'] for t in ts if t['strides'] is not None]
            slides = [t['slide'] for t in ts if t['slide'] is not None]
            straight = median(r['straight'].get(gait, []))
            visible = (median(slides) or 0) > VISIBLE_PX and (straight is None or (median(slides) or 0) >= 2 * straight)
            say(f'    turns at {gait}: {len(ts)}, ticks {spread([t["ticks"] for t in ts])}; strides {spread(strides)}; '
                f'angle {spread([abs(t["angle"]) for t in ts])}; feet {num(median(slides))} px a tick against '
                f'{num(straight)} straight: {"VISIBLE" if visible else "not visible"}')
        for key in ('starts', 'stops'):
            for s in r[key]:
                quick = s['strides'] is not None and s['strides'] < 0.5
                say(f'    {key[:-1]} to/from {s["gait"]}: {s["ticks"]} ticks = {num(s["strides"])} strides '
                    f'({"under half a stride" if quick else "half a stride or more"}), feet {num(s["slide"])} px a tick '
                    f'(top {num(s["slide_top"])})')


def judged(folder, only=None):
    """Every recording of a scene folder read, and each animal with gaits (only: the one of that name) judged on the
    scene's one line of moments, laid from every animal's as the replay page lays it (tools/replay.py): each picture's
    game tick (the server's tick, read live for each animal, set right by the others drawn with it) and the gaps."""
    paths = sorted(glob.glob(os.path.join(folder, 'body.jsonl.gz')) + glob.glob(os.path.join(folder, 'body_*.jsonl.gz')))
    every = [a for a in (Animal(p) for p in paths) if a.frames]
    if not every:
        return []
    _, slots, tick_at, _, since_gap = recording.line_up([a.keys() for a in every],
                                                        [[f.get('ft') for f in a.frames] for a in every])
    ground = recording.Ground([e for a in every for e in a.blocks])
    animals = []
    for a, sl in zip(every, slots):
        if a.gaits and (only is None or a.name == only):
            a.judge(ground, [tick_at[s] for s in sl], [since_gap[s] for s in sl])
            animals.append(a)
    return animals


def main(argv):
    only = None
    if '--animal' in argv:
        k = argv.index('--animal')
        only = argv[k + 1]
        argv = argv[:k] + argv[k + 2:]
    if not argv:
        print(__doc__)
        return 1
    for folder in argv:
        animals = judged(folder, only)
        lines = []
        say = lines.append
        say(f'Turn report for {folder}: {len(animals)} animals with gaits recorded')
        if animals:
            results = []
            for a in animals:
                r = report_animal(a, say)
                if r:
                    results.append((a.name, r))
            summary(results, say)
        text = '\n'.join(lines)
        print(text)
        try:
            with open(os.path.join(folder, 'turn_report.txt'), 'w', encoding='utf-8') as f:
                f.write(text + '\n')
        except OSError as e:
            print(f'cannot write the report: {e}', file=sys.stderr)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
