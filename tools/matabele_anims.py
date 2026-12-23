"""The Matabele ant's clips (M8 step 1, 2026-10-23): the walks, the turns, standing, the attack, dying and carrying
termites, for the major and the minor, made from the model the user approved (tools/matabele_models.py) with the
shared motion library (tools/ant_motion.py) and its gait maker, the way the termites' walks were made
(docs/plans/termite-walks.md). The clips are written next to the model in the savanna mod (drafts in drafts/savanna/
until the user put the ant into the game, 2026-10-23), where the game, the animation lab and the pose viewer read them.

Run from the project folder:
  python tools/matabele_anims.py                 writes the draft models (matabele_models.py), then every clip
  python tools/matabele_anims.py rescue          only the rescue clips, into the files as they are
  python tools/anim_lab.py check matabele_major  the lab's checks (and matabele_minor); `all` for the pictures
  python tools/ant_pose_viewer.py matabele       the pose viewer page with every clip playing, for the user

The real animal (Megaponera analis; Erik Frank's studies in Ivory Coast, docs/DESIGN.md "Matabele ants and the first
fights") and what each clip takes from it:
  walks     Ants walk an alternating tripod (L1 R2 L3, then R1 L2 R3), faster mostly by longer strides and a smaller
            share of each step on the ground, looser when slow (Wahl et al. 2015); the ant's three walks, the same
            gait maker numbers (lag 0.58 slow, 0.53), each picked by speed in body lengths a second as the other
            species'. The Matabele's long legs reach far: its strides are longer for its body than the harvester's.
            Raid columns march fast and tight, the antennae low, sweeping the scent trail on the ground ahead.
            Majors and minors march together at one speed, so a minor plays the fast walk where a major walks.
  idle      Standing: the antennae feeling about, the head turning a little, the jaws working once, the gaster
            slowly breathing.
  attack    Majors bite (they break the termites' mud and crush), minors sting (the sting paralyses); either can do
            both. A ponerine stings by curling its gaster forward under its body, the sting reaching ahead between
            its legs to the prey in its jaws. Two, by where the termite is (see ATTACKS); the queen has none yet.
  death     The legs kick, give way and curl in under the body (a dead insect's legs fold as its muscles contract),
            the antennae and the gaster curl, and it tips onto its side. The clip does the whole fall itself, so in
            the game the renderer's own tip-over must be switched off for this ant (when it goes in).
  carry     Majors carry a stack of up to about 10 paralysed termites crosswise in their jaws, the head held high so
            the stack clears the ground; minors 1 or 2, the head lower (Frank). Played over the walk by the head's
            own player, like the harvester's carry; the termites themselves are a load the game draws at the jaws.

Conventions are the motion library's: geo units, the head to -Z, left is +X; a positive X turn tips a forward-pointing
part (head, antenna, forebody) down and a backward-pointing one (the gaster) up; a positive Y turn swings a left
antenna in toward the middle; the left jaw opens with a negative Y turn. Clips are made in role names (the body plan's)
and renamed to the model's bone names as they are written. Every number is my pick, to confirm, unless it says real.
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import ant_motion as mo  # noqa: E402
import anim_lab as lab  # noqa: E402
import body_plan  # noqa: E402
import matabele_climb  # noqa: E402
import matabele_models as mm  # noqa: E402

MODELS = mm.GAME_MODELS      # the major, the minor and (2026-10-24) the queen
_RIGS = {}


def rig(name):
    """The model ready for the motion library (read from its draft geo file, built once)."""
    if name not in _RIGS:
        _RIGS[name] = mo.Rig(lab.Model(name))
    return _RIGS[name]


IO = 'easeInOutSine'


def keys(frames, channel='rotation', easing=IO):
    """Key frames (time, [x, y, z]) eased between, as GeckoLib plays them."""
    return {channel: {f'{t:g}': {'vector': [round(v, 2) for v in vec], 'easing': easing} for t, vec in frames}}


def still(**bones):
    """A still pose: bone -> turn [x, y, z] (or 'body_pos' -> the body's offset)."""
    out = {}
    for name, vec in bones.items():
        if name == 'body_pos':
            out.setdefault('body', {}).update(keys([(0, vec)], 'position'))
        else:
            out[name] = keys([(0, vec)])
    return out


# --- the antennae following the trail ---------------------------------------------------------------------------
# A raiding Matabele follows the scent line its scout laid, the antennae held low and forward, sweeping from side to
# side just over the ground (trail-following ants sweep the trail with their antennae, the two out of step). The whip
# is bent TRAIL_WHIP down, the tip at its lowest TRAIL_REST over the ground, the sweep TRAIL_SWEEP each way about a
# base turned TRAIL_OUT outward.
TRAIL_WHIP, TRAIL_REST, TRAIL_SWEEP, TRAIL_OUT = 14.0, 0.25, 9.0, 2.0


def lowest(rig_, side, pose):
    """The lowest point of a side's antenna in a pose (a still pose as mo.pose_of takes)."""
    model, p = rig_.model, mo.pose_of(pose)
    chain = model.plan.antennae[side]
    return min(model.world(bn, q, p)[1] for bn, corners, _ in model.cubes if bn in chain for q in corners)


def ground_angle(rig_, side, base_y, whip, rest, extra=None):
    """The antenna's base turn down (X, degrees) that puts its lowest point `rest` over the ground, the base swung
    base_y (Y) and the whip bent `whip` (X); extra: other bones of the pose (the head raised, ...)."""
    a1, a2 = rig_.model.plan.antennae[side]
    lo, hi = -60.0, 90.0
    for _ in range(40):
        mid = (lo + hi) / 2
        pose = dict(extra or {}, **{a1: [mid, base_y, 0], a2: [whip, 0, 0]})
        if lowest(rig_, side, pose) > rig_.ground + rest:
            lo = mid
        else:
            hi = mid
    return lo


def trail_antennae(track, rig_, seconds, raise_by=0.0, extra=None, n=40):
    """The walking antennae: low over the trail, sweeping side to side out of step (see TRAIL_WHIP). raise_by: the
    whole antenna that much higher (degrees). The sweep's outermost point is where the tip comes lowest."""
    for side, ph, sy in (('l', 0.0, 1), ('r', 0.5, -1)):
        a1, a2 = rig_.model.plan.antennae[side]
        down = ground_angle(rig_, side, -sy * (TRAIL_OUT + TRAIL_SWEEP), TRAIL_WHIP, TRAIL_REST, extra)
        down = min(down, ground_angle(rig_, side, -sy * (TRAIL_OUT - TRAIL_SWEEP), TRAIL_WHIP, TRAIL_REST, extra))
        for i in range(n + 1):
            t = seconds * i / n
            sweep = mo.waves(t, seconds, [(1, TRAIL_SWEEP, ph)])
            bob = mo.waves(t, seconds, [(2, 1.5, ph + 0.1)])
            track.put(a1, t, [down - raise_by - 1.5 + bob, -sy * (TRAIL_OUT + sweep), 0])
            track.put(a2, t, [TRAIL_WHIP + mo.waves(t, seconds, [(1, 4, ph - 0.12)]), 0, 0])


# --- the walks ------------------------------------------------------------------------------------------------------
# Three walks as the other species' (WALK_BANDS in body lengths a second, the same bands): the Matabele's long legs
# reach a sweep of about 7 units with the feet planted (0.4 body lengths a step, the harvester's model 0.48 at most),
# so slow 4.4, walking 5.6, fast 6.6 units (0.27, 0.33, 0.40 body lengths a stride with the antennae counted, longer
# than the harvester's for the body, as long-legged runners take). Duty factors the ant's (0.68 / 0.62 / 0.55, the middle
# legs longer in the slower two). A foot lifts a third of its hip's height (the long legs swing high enough with that);
# the forebody sways 1.5 degrees and the gaster 2.5 against it (a slender runner, steadier than the harvester's 2 and 3),
# the body bobs 0.05 units. Key frames 80 / 60 / 40 a cycle.
WALK_SECONDS = 0.5
# The band edges are lowered from the other species' (1.6, 3.7) so the ants' marching speed, 3 blocks a second (the user,
# 2026-10-23), lies well inside a band: the major's 1.75 body lengths a second in the walk, the minor's 3.9 in the fast walk.
WALK_BANDS = {'walk_slow': (0.0, 1.2), 'walk': (1.2, 3.4), 'walk_fast': (3.4, 999.0)}
GAITS = {'walk_slow': dict(sweep=4.4, duty=0.68, middle_duty=0.72, phases=mo.LOOSE_TRIPOD, keys=80),
         'walk': dict(sweep=5.6, duty=0.62, middle_duty=0.67, keys=60),
         'walk_fast': dict(sweep=6.6, duty=0.55, keys=40)}
LIFT_SHARE, BOB, SWAY, GASTER_SWAY = 0.33, 0.05, 1.5, 2.5
# Walking with legs bitten off (M8 step 2d): one walk for every way of losing 1 or 2 legs ("walk_lost_l2",
# "walk_lost_l1_r3"), played at any speed (the game slows a hurt ant anyway). The steps are the gait maker's rule over
# the legs left, with the lag (how far each foot lands after the one behind it) and the feet's time down picked per
# case: the shortest time down, then the lag closest to the tripod's 0.53, that keep 3 feet on the ground at every
# moment with one leg gone, 2 with two gone (the four left then trot in diagonal pairs, Hughes 1957). The tripod rule
# alone leaves too few down at times (the legs left on one side bunch up): a hurt insect goes over toward the wave gait
# of slow walkers (a smaller lag, Wilson 1966). The stump is held up still.
LOST_WALK = dict(sweep=5.6, keys=60)
LOST_LAGS = [round(0.53 - 0.01 * i, 2) for i in range(34)]          # 0.53 down to 0.20
LOST_DUTIES = [round(0.62 + 0.02 * i, 2) for i in range(12)]        # 0.62 up to 0.84
LOST_MIDDLE_EXTRA = 0.03        # the middle legs a little longer down, as in the walks


def feet_down_fewest(phases, duty, middle, samples=400, margin=0.02):
    """The fewest feet down at any moment of the cycle (each foot's time down shortened by margin, for the lab's)."""
    fewest = 6
    for i in range(samples):
        p = i / samples
        down = 0
        for key, at in phases.items():
            d = (middle if key[1] == '2' else duty) - margin
            down += ((p - at) % 1.0) < d
        fewest = min(fewest, down)
    return fewest


def lost_gait(lost):
    """The step moments and the time down for a walk with these legs gone (see LOST_WALK)."""
    least = 3 if len(lost) == 1 else 2
    for duty in LOST_DUTIES:
        for lag in LOST_LAGS:
            phases = mo.gait(lag=lag, lost=lost)
            middle = round(duty + LOST_MIDDLE_EXTRA, 2)
            if feet_down_fewest(phases, duty, middle) >= least:
                return dict(phases=phases, duty=duty, middle_duty=middle)
    raise ValueError(f'no gait keeps 3 feet down with {lost} gone')


def lost_combos():
    """Every way of losing 1 or 2 legs, as tuples of leg keys in the gait maker's order (l1 r1 l2 r2 l3 r3)."""
    legs = mo.INSECT_LEGS
    return [(a,) for a in legs] + [(a, b) for i, a in enumerate(legs) for b in legs[i + 1:]]


def lost_clip_name(lost):
    return 'walk_lost_' + '_'.join(lost)
# Dragging a termite soldier clamped on a leg (M8 step 2c; Frank et al. 2017: the worst handicap measured, the ant
# crawling home at a crawl): one walk for each leg it may hold ("walk_clamped_l2"). The held leg takes no step: it is
# held stiff out to the side and back (CLAMP_HELD, units), the soldier's weight dragging on it; the other five step by
# the gait maker's rule for a leg gone (lost_gait), short and slow, the body low (CLAMP_LOW). CLAMP_LEAN (degrees of
# the forebody's roll), CLAMP_LOOK and CLAMP_HEAD (its turn and the head's toward the foe) are left at 0: any lean or
# turn the anim lab tried put an antenna in the floor or a front leg through the head. Played at the crawl the game
# gives it (75 percent slower). Standing, it twists round to bite at the termite (clamp_twist_l, _r, by the side held):
# the front leg on that side braced out wide (CLAMP_BRACE: out, forward), the forebody and head swing round and down
# toward the leg, the jaws snap at it twice and pull, then it straightens (CLAMP_TWIST; a stiff-bodied ant: past about
# 16 degrees of turn in all the front leg goes through the head). All my picks, to confirm.
CLAMP_WALK = dict(sweep=3.2, keys=60)
CLAMP_HELD = (2.2, 0.4, 1.6)
CLAMP_LOW, CLAMP_LEAN, CLAMP_LOOK, CLAMP_HEAD = -0.3, 0.0, 0.0, 0.0
CLAMP_BRACE = (1.5, -0.6)
CLAMP_TWIST = dict(seconds=2.4, fore=8.0, head=8.0, bow=8.0)


def clamp_side(leg):
    return 1 if leg[0] == 'l' else -1


def clamped_walk(name, leg):
    """The walk dragging a soldier clamped on this leg (see CLAMP_WALK)."""
    r = rig(name)
    lift = LIFT_SHARE * r.legs['l2'].H[1] * 0.8
    side = clamp_side(leg)
    g = dict(CLAMP_WALK, **lost_gait((leg,)))
    turn = -side * CLAMP_LOOK                       # a positive Y turn swings the head to the right
    still_ = {'forebody': [2.0, turn, side * CLAMP_LEAN], 'head': [-4.0, -side * CLAMP_HEAD, 0], 'body_pos': [0, CLAMP_LOW, 0]}
    tr, stride, report = mo.walk(r, WALK_SECONDS, lift=lift, bob=BOB * 0.6, sway=SWAY, gaster_sway=GASTER_SWAY,
                                 still=still_, held={leg: CLAMP_HELD}, **g)
    if report['worst_miss'] > 0.05:
        raise ValueError(f'{name} walk_clamped_{leg}: a foot misses its path by {report["worst_miss"]:.3f}')
    trail_antennae(tr, r, WALK_SECONDS, raise_by=4.0, extra={'head': still_['head']})
    return {'loop': True, 'animation_length': WALK_SECONDS,
            'timeline': {'0': f'stride {stride:.4f}', '0.001': f'swap {report["swap"]:.4f}'}, 'bones': tr.bones()}


def clamp_twist(name, side_word):
    """Standing, twisting round to bite at the soldier on a leg of this side (see CLAMP_TWIST)."""
    r = rig(name)
    side = 1 if side_word == 'l' else -1
    T, F, H, B = (CLAMP_TWIST[k] for k in ('seconds', 'fore', 'head', 'bow'))
    held = f'{side_word}2'
    fore = [(0, [0, 0, 0]), (0.35, [6, -side * F, side * 3]), (1.6, [6, -side * F, side * 3]), (2.0, [0, 0, 0]), (T, [0, 0, 0])]
    head = [(0, [0, 0, 0]), (0.4, [B, -side * H, 0]), (0.7, [B + 2, -side * H, 0]), (0.85, [B, -side * H, 0]),
            (1.15, [B + 2, -side * H, 0]), (1.3, [B - 4, -side * (H - 4), 0]), (1.6, [B, -side * H, 0]),
            (2.0, [0, 0, 0]), (T, [0, 0, 0])]
    jaw = [(0, 0), (0.45, 22), (0.62, -8), (0.8, 18), (1.0, -8), (1.45, -8), (1.6, 0), (T, 0)]

    def body_at(t):
        out = {'forebody': curve(fore, t), 'head': curve(head, t), 'body_pos': [0, CLAMP_LOW, 0]}
        out.update(jaws(curve([(a, [b, 0, 0]) for a, b in jaw], t)[0]))
        return out

    leg = r.legs[held]
    sx, sy, sz = r.stance(held)
    out_ = (sx + CLAMP_HELD[0] * leg.out, sy + CLAMP_HELD[1], sz + CLAMP_HELD[2])
    front = f'{side_word}1'                         # the front leg on that side braced out wide, clear of the turning head
    fx, fy, fz = r.stance(front)
    front_ = (fx + CLAMP_BRACE[0] * r.legs[front].out, fy, fz + CLAMP_BRACE[1])
    clip, worst = posed_clip(name, T, body_at, feet_at=lambda t: {held: out_, front: front_}, loop=True)
    return clip, worst


def clamp_clips(name):
    """Every clamped walk and the two twists of one model."""
    clips = {}
    for leg in mo.INSECT_LEGS:
        clips[f'walk_clamped_{leg}'] = clamped_walk(name, leg)
    for side in ('l', 'r'):
        made, miss = clamp_twist(name, side)
        if miss > 0.05:
            raise ValueError(f'{name} clamp_twist_{side}: a planted foot misses its place by {miss:.3f}')
        clips[f'clamp_twist_{side}'] = made
    return clips


# Turning on the spot (the ant's way, 40 degrees a cycle): the long front legs step round 1.0 unit wider and stay down
# a little less (so they clear the jaws), the others 0.4 wider; the forebody leads 2 degrees into the turn.
TURN_DEGREES = 40.0
TURN = dict(duty={1: 0.45, 2: 0.6, 3: 0.6}, wide={1: 1.0, 2: 0.4, 3: 0.4}, lead=2.0, keys=80)


def walk_clips(name):
    """The walks and the turns of one model, with their notes (stride, swap, speeds; turn, swap, reach)."""
    r = rig(name)
    lift = LIFT_SHARE * r.legs['l2'].H[1]
    body = r.model.length
    clips = {}
    for gear, g in GAITS.items():
        tr, stride, report = mo.walk(r, WALK_SECONDS, lift=lift, bob=BOB, sway=SWAY, gaster_sway=GASTER_SWAY, **g)
        if report['worst_miss'] > 0.05:
            raise ValueError(f'{name} {gear}: a foot misses its path by {report["worst_miss"]:.3f}')
        trail_antennae(tr, r, WALK_SECONDS)
        band = WALK_BANDS[gear]
        clips[gear] = {'loop': True, 'animation_length': WALK_SECONDS,
                       'timeline': {'0': f'stride {stride:.4f}', '0.001': f'swap {report["swap"]:.4f}',
                                    '0.002': f'speeds {band[0] * body:.2f} {band[1] * body:.2f}'},
                       'bones': tr.bones()}
    if name != mm.QUEEN:                                    # the queen does not fight yet (2e), so keeps her legs
        for lost in lost_combos():
            g = dict(LOST_WALK, **lost_gait(lost))
            tr, stride, report = mo.walk(r, WALK_SECONDS, lift=lift, bob=BOB, sway=SWAY, gaster_sway=GASTER_SWAY,
                                         lost=lost, **g)
            if report['worst_miss'] > 0.05:
                raise ValueError(f'{name} {lost_clip_name(lost)}: a foot misses its path by {report["worst_miss"]:.3f}')
            trail_antennae(tr, r, WALK_SECONDS)
            clips[lost_clip_name(lost)] = {'loop': True, 'animation_length': WALK_SECONDS,
                                           'timeline': {'0': f'stride {stride:.4f}', '0.001': f'swap {report["swap"]:.4f}'},
                                           'bones': tr.bones()}
    for clip, degrees in (('turn_r', TURN_DEGREES), ('turn_l', -TURN_DEGREES)):
        tr, report = mo.turn(r, WALK_SECONDS, degrees, lift=lift, **TURN)
        if report['worst_miss'] > 0.05:
            raise ValueError(f'{name} {clip}: a foot misses its path by {report["worst_miss"]:.3f}')
        trail_antennae(tr, r, WALK_SECONDS)
        clips[clip] = {'loop': True, 'animation_length': WALK_SECONDS,
                       'timeline': {'0': f'turn {degrees:g}', '0.001': f'swap {report["swap"]:.4f}',
                                    '0.002': f'reach {report["reach"]:.2f}'},
                       'bones': tr.bones()}
    return clips


# --- clips built pose by pose ---------------------------------------------------------------------------------------
# The standing clips (attack, death) are written as smooth curves of the body's pose over time; at each moment the legs
# are solved so the feet stand where they should (planted, or lifted and folded in dying), and the whole body is
# raised just enough that nothing but the legs goes under the floor (a gaster curled under lifts the ant onto its toes,
# as a stinging ant rises).
FRAME = 0.02            # seconds between solved poses


def curve(frames, t):
    """A vector eased between key frames [(time, [x, y, z]), ...] (the first and the last held outside them)."""
    if t <= frames[0][0]:
        return list(frames[0][1])
    for (t0, a), (t1, b) in zip(frames, frames[1:]):
        if t <= t1:
            s = (t - t0) / (t1 - t0) if t1 > t0 else 1.0
            s = 0.5 - 0.5 * math.cos(math.pi * s)
            return [x + (y - x) * s for x, y in zip(a, b)]
    return list(frames[-1][1])


def lowest_body(rig_, still_, rim=None):
    """The lowest point of the body without its legs and antennae in a still pose; with rim (z), only of the parts
    behind it (ahead of the rim is a hole: a broken tunnel the head and the sting reach down into)."""
    m = rig_.model
    pose = mo.pose_of(still_)
    xf = m.transforms(pose)
    return min(p[1] for b, corners, _ in m.posed(pose, xf)
               if m.leg_of(b) is None and not m.is_antenna(b) for p in corners if rim is None or p[2] > rim)


def posed_clip(name, seconds, body_at, feet_at=None, antennae_at=None, gap=0.2, loop=False, tol=0.005, smooth=0.0,
               rim=None, frame=FRAME):
    """A clip solved pose by pose: body_at(t) -> a still pose of the body (body_pos and role -> turn, no legs);
    feet_at(t) -> {leg: where its foot is} (default: planted where it stands); antennae_at(t, pose) -> the antennae's
    turns for the finished body pose. The body is lifted so nothing but legs and antennae comes nearer the floor than
    gap; smooth (seconds): the lift eased over about that long, so the body rises ahead of a part swinging down and
    settles after it, never jerked up from one frame to the next; rim (z): a hole ahead of it, where parts may go down
    below the floor. Returns the clip and the worst foot miss (units)."""
    r = rig(name)
    tr = mo.Track(r)
    n = max(2, round(seconds / frame))
    guess, worst = None, 0.0
    needs = [r.ground + gap - lowest_body(r, body_at(seconds * i / n), rim) for i in range(n + 1)]
    if smooth > 0:
        w = max(1, round(smooth / FRAME))
        peak = [max(needs[max(0, i - w):i + w + 1]) for i in range(n + 1)]
        eased = [sum(peak[max(0, i - w):i + w + 1]) / len(peak[max(0, i - w):i + w + 1]) for i in range(n + 1)]
        needs = [max(a, b) for a, b in zip(needs, eased)]
    for i in range(n + 1):
        t = seconds * i / n
        body = body_at(t)
        need = needs[i]
        if need > 0:
            x, y, z = body.get('body_pos', [0, 0, 0])
            body['body_pos'] = [x, y + need, z]
        turns, guess, miss = mo.stand(r, body, feet_at(t) if feet_at else None, guess)
        worst = max(worst, miss)
        pose = dict(body, **turns)
        if antennae_at:
            pose.update(antennae_at(t, pose))
        tr.pose(t, pose)
    return {'loop': loop, 'animation_length': seconds, 'bones': tr.bones(tol)}, worst


def jaws(open_by):
    """The jaws turned open_by degrees each from their rest (open 16 at rest; -16 shuts them, tip to tip)."""
    return {'mandible_l': [0, -open_by, 0], 'mandible_r': [0, open_by, 0]}


# How a curl is shared along the gaster: a worker's at the waist and the pinch (petiole 0.4, the gaster's joint 0.35, its
# pinch 0.25, as its body plan's waist); the queen's (2026-10-24) less at the waist and the rest plate by plate down her
# swollen gaster, so it bends in a curve as a real gaster does, each plate turning a little on the one before (my picks).
CURL_SHARES = {'worker': {'petiole': 0.4, 'gaster_front': 0.35, 'gaster_back': 0.25},
               mm.QUEEN: {'petiole': 0.3, 'gaster_front': 0.25, 'gaster_back': 0.15, 'gaster_mid': 0.12,
                          'gaster_end': 0.1, 'gaster_tip': 0.08}}


def gaster(curl, name=None):
    """The gaster curled curl degrees under the body, shared along it by CURL_SHARES (a backward-pointing part curls
    under with a negative X turn)."""
    return {b: [-s * curl, 0, 0] for b, s in CURL_SHARES.get(name, CURL_SHARES['worker']).items()}


# --- standing ---------------------------------------------------------------------------------------------------------
# Standing about (the harvester's idle, a Matabele's slower: a big ponerine stands still more): the antennae feel about,
# each on its own rhythm, the head turns a little to each side, the jaws work once, the gaster breathes.
IDLE_SECONDS = 4.0


def idle(name=None):
    T = IDLE_SECONDS
    breath = 2 if name == mm.QUEEN else -3       # the queen's gaster hangs low: it breathes up, never into the floor
    return {
        'antenna_l_1': keys([(0, [0, 0, 0]), (0.8, [10, 12, 0]), (1.7, [-5, 3, 0]), (2.5, [7, -5, 0]), (3.3, [-3, 7, 0]), (T, [0, 0, 0])]),
        'antenna_r_1': keys([(0, [0, 0, 0]), (0.6, [-5, -5, 0]), (1.4, [9, -12, 0]), (2.5, [-3, 2, 0]), (3.1, [7, -7, 0]), (T, [0, 0, 0])]),
        'antenna_l_2': keys([(0, [0, 0, 0]), (1.0, [8, 0, 0]), (1.3, [-4, 0, 0]), (2.7, [5, 0, 0]), (T, [0, 0, 0])]),
        'antenna_r_2': keys([(0, [0, 0, 0]), (0.7, [-4, 0, 0]), (1.8, [8, 0, 0]), (2.1, [0, 0, 0]), (3.5, [5, 0, 0]), (T, [0, 0, 0])]),
        'head': keys([(0, [0, 0, 0]), (1.2, [2, 7, 0]), (2.0, [2, 7, 0]), (3.0, [0, -5, 0]), (T, [0, 0, 0])]),
        'gaster_front': keys([(0, [0, 0, 0]), (T / 2, [breath, 0, 0]), (T, [0, 0, 0])]),
        'mandible_l': keys([(0, [0, 0, 0]), (2.5, [0, 0, 0]), (2.65, [0, 10, 0]), (2.95, [0, 0, 0]), (T, [0, 0, 0])]),
        'mandible_r': keys([(0, [0, 0, 0]), (2.5, [0, 0, 0]), (2.65, [0, -10, 0]), (2.95, [0, 0, 0]), (T, [0, 0, 0])]),
    }



# --- resting (M8 step 3Q, 2026-11-05) ----------------------------------------------------------------------------------
# Real ants nap many times a day (fire ant workers about 250 naps of about a minute, Cassill et al. 2009), the queen
# too; in a nap the body sinks toward the floor, the antennae fold back and droop, the head dips and the jaws hang a
# little open; only the gaster breathes. sleep_twitch adds the quick antenna flicks of deeper sleep (Cassill's "rapid
# antennal movement") and a twitch of the jaws. As the harvester's (ant_models.sleep), the body let down by the legs
# (the feet stay where they stand), a Matabele's by about a tenth of its front leg. My picks, to confirm.
NAP_SECONDS = 6.0
NAP_DROP = 0.1              # how far the body sinks, a share of the front leg's length
NAP_GAP = 0.05              # how near the floor the body may come (units)


def nap(name, twitch=False):
    """The sleep clip (or sleep_twitch) and the worst foot miss."""
    T = NAP_SECONDS
    r = rig(name)
    leg = r.legs[r.front_left]
    drop = NAP_DROP * (mo.length(mo.sub(leg.K, leg.H)) + mo.length(mo.sub(leg.A, leg.K)))
    breath = [(0, [2.0 if name == mm.QUEEN else -2.0, 0, 0]), (T / 2, [4.0 if name == mm.QUEEN else -4.0, 0, 0]),
              (T, [2.0 if name == mm.QUEEN else -2.0, 0, 0])]
    flick_l = [(0, [0, 0, 0]), (1.4, [0, 0, 0]), (1.5, [-9, 0, 0]), (1.6, [0, 0, 0]), (1.7, [-7, 0, 0]), (1.8, [0, 0, 0]),
               (4.2, [0, 0, 0]), (4.3, [-6, 0, 0]), (4.4, [0, 0, 0]), (T, [0, 0, 0])]
    flick_r = [(0, [0, 0, 0]), (2.9, [0, 0, 0]), (3.0, [-8, 0, 0]), (3.1, [0, 0, 0]), (3.2, [-9, 0, 0]), (3.3, [0, 0, 0]),
               (3.4, [-5, 0, 0]), (3.5, [0, 0, 0]), (T, [0, 0, 0])]
    jaw_twitch = [(0, [0, 0, 0]), (5.0, [0, 0, 0]), (5.1, [0, 6, 0]), (5.3, [0, 0, 0]), (T, [0, 0, 0])]

    def body_at(t):
        pose = {'body_pos': [0, -drop, 0], 'head': [8, 0, 0], 'gaster_front': curve(breath, t),
                'antenna_l_1': [24, -16, 0], 'antenna_r_1': [24, 16, 0], 'antenna_l_2': [30, 0, 0], 'antenna_r_2': [30, 0, 0]}
        pose.update(jaws(-4))
        if twitch:
            pose['antenna_l_2'] = [30 + curve(flick_l, t)[0], 0, 0]
            pose['antenna_r_2'] = [30 + curve(flick_r, t)[0], 0, 0]
            j = curve(jaw_twitch, t)[1]
            pose['mandible_l'] = [0, 4 + j, 0]
            pose['mandible_r'] = [0, -4 - j, 0]
        return gm.settle(r, pose, NAP_GAP)                 # the drooping whips laid just over the floor
    import groom_motion as gm
    return posed_clip(name, T, body_at, gap=NAP_GAP, loop=True, smooth=0.0)


def rest_clips(name):
    """M8 step 3Q: the naps, cleaning the antennae (groom_antenna_l, _r, _both: GroomGoal plays them) and cleaning a
    nestmate (groom_nestmate), each checked: no planted foot off its place."""
    import groom_motion as gm
    clips = {}
    for clip, twitch in (('sleep', False), ('sleep_twitch', True)):
        made, miss = nap(name, twitch)
        if miss > 0.05:
            raise ValueError(f'{name} {clip}: a planted foot misses its place by {miss:.3f}')
        clips[clip] = made
    clips.update(gm.groom_clips(rig(name), gm.MATABELE))
    if name != 'matabele_queen':   # (workers clean nestmates, AllogroomGoal; the queen is cleaned, never cleans)
        made, miss = gm.groom_nestmate(rig(name))
        if miss > 0.05:
            raise ValueError(f'{name} groom_nestmate: a planted foot misses its place by {miss:.3f}')
        clips['groom_nestmate'] = made
    return clips


# --- rescue and wound care (M8 step 5, 2026-11-07) ----------------------------------------------------------------------
# carried: a hurt Megaponera touched by a nestmate's feelers folds itself into the "pupal pose" (Frank et al. 2017, "Saving the
#   injured"): legs drawn in tight, the gaster curled; one that keeps its legs out is dropped (Frank et al. 2018). Held on
#   her back by the waist, her head the way they go: my picks. The clip itself lays her on her back on her own floor, so
#   she looks the same in the jaws and set down; its note `held y z` is the point of her the jaws hold (the game draws
#   that point at her carrier's jaws, client/HeldNestmate). A slow breath, and now and then a feeler stirs.
# laid_answer_l, laid_answer_r, laid_up: set down in the hurt room ("Still With Me?", RescueGoal): she lifts her head a little and one
#   feeler to meet her rescuer's, and it sinks again; and rolls over on to her legs. The answer is invented (Astra's idea);
#   that nestmates touch the wounded with their feelers is real (Frank et al. 2017 and 2018).
# carry_hurt: the carrier's head and jaws round her, the feelers stroking her (over the walk, as carry); hurt_down: she bends
#   her legs, lays her down and opens her jaws; hurt_ask: she bows to her head, touches it, waits, and touches it twice more.
# gland_dab: treating an infected wound (Frank et al. 2023): the ant reaches back with a front leg to the opening of its
#   metapleural gland at the back of its thorax (the leg goes as near as it can), draws the leg through its jaws, then
#   bows over the nestmate and works the secretion onto the wound with its jaws, the antennae tapping; then again with the
#   other front leg. Where each part goes and how long: my picks, to confirm in the pose viewer.
DAB_SECONDS = 4.0
GLAND_OUT = 3.2               # where the foot goes beside the gland's opening, out from the middle (body sizes)
GLAND_LEG = '2'
GLAND_CLEAR = 0.4             # the reaching thigh kept at least this share of its length out from the body
GLAND_TURN = 6.0               # the forebody turned toward the reaching side (degrees)
GLAND_UP = 1.0
GLAND_SWING = 1.2             # how wide the reaching leg swings round the thorax (body sizes)


CARRIED_SECONDS = 9.0
CARRIED_HUG = {'1': (1.7, 0.2, -8.2), '2': (2.6, 1.6, -4.0), '3': (2.2, 1.0, -1.2)}    # her feet, round her own gaster
CARRIED_CURL = {'petiole': -62, 'gaster_front': -44, 'gaster_back': -30}
CARRIED_GRIP = (0.0, 5.2, 1.3)      # the point of her the jaws hold: just behind her waist
CARRY_HURT_HEAD = 5.0               # the carrier's head this far nose down, on every model, so she hangs a little nose down
ANSWER_SECONDS, UP_SECONDS, DOWN_SECONDS, ASK_SECONDS = 3.2, 1.4, 0.9, 5.4
ASK_AHEAD = 0.82      # how far ahead of her middle her feelers touch: over the wounded one's head (a share of her length; RescueGoal.ASK_AHEAD)
HEAD_AHEAD = 0.44     # and where on the wounded one that is, ahead of her middle (RescueGoal.HEAD_AHEAD)
ANSWER_AT = 2.0       # the wounded one answers from this moment of hurt_ask on (RescueGoal.ASK_ANSWER)
LENGTHS = {'matabele_major': 23.79, 'matabele_minor': 23.02}      # each model's length in its own units (InsectSizes)
ASK_TAPS = ((0.5, 1.9), (3.6, 4.25), (4.3, 4.95))      # when her feelers touch; the answer starts at ANSWER_AT


def window(t, a, b, rise=0.45, fall=0.45):
    """0 to 1 and back to 0, eased: up from a on, down till b."""
    def ease(u):
        u = max(0.0, min(1.0, u))
        return u * u * (3 - 2 * u)
    return ease((t - a) / rise) * ease((b - t) / fall)


def folded(name, breath=0.0):
    """Her folded pose standing up, before she is turned on her back (a still pose, legs too)."""
    r = rig(name)
    body = dict(head=[-12, 0, 0], antenna_l_1=[40, -35, 0], antenna_r_1=[40, 35, 0], antenna_l_2=[45, 0, 0],
                antenna_r_2=[45, 0, 0], **jaws(-10), **{b: [v + breath, 0, 0] for b, v in CARRIED_CURL.items()})
    feet = {k: (CARRIED_HUG[k[1]][0] * (1 if k[0] == 'l' else -1), *CARRIED_HUG[k[1]][1:]) for k in r.legs}
    if name not in _FOLDS:
        _FOLDS[name] = {}
        for k, leg in r.legs.items():               # (of the ways to put a foot there, the one with the knee lowest: she lies on her back)
            ways = []
            for start in ((0, 0, 0, 0), (0, 40, 0, 0), (0, -40, 0, 0), (40, 0, 0, 0), (-40, 0, 0, 0)):
                q, off = leg.reach(feet[k], mo.pose_of(body), start)
                turns = dict(zip((leg.hip, leg.knee, leg.foot), leg.file_turns(q)))
                top = max(c[1] for b, cs, _ in r.model.posed(mo.pose_of(dict(body, **turns))) if r.model.leg_of(b) == k for c in cs)
                ways.append((off > 0.3, round(top, 2), start, turns))
            _FOLDS[name].update(min(ways, key=lambda w: w[:3])[3])
    return dict(body, **_FOLDS[name])


_FOLDS = {}


def on_her_back(name, pose, roll=180.0, gap=0.05):
    """The pose rolled over (180: on her back), lying on her floor: nothing but legs and feelers nearer it than gap."""
    pose = dict(pose, body=[0, 0, roll], body_pos=[0, 0, 0])
    pose['body_pos'] = [0, rig(name).ground + gap - lowest_body(rig(name), pose), 0]
    return pose


def carried(name):
    """The carried clip (folded, on her back) with its note of where the jaws hold her."""
    r = rig(name)
    tr = mo.Track(r)
    T = CARRIED_SECONDS
    lift = on_her_back(name, folded(name))['body_pos']
    n = round(T / 0.05)
    for i in range(n + 1):
        t = T * i / n
        pose = dict(folded(name, 2.0 * math.sin(2 * math.pi * 3 * t / T)), body=[0, 0, 180], body_pos=lift)
        for side, s, (a, b) in (('l', 1, (1.2, 3.2)), ('r', -1, (5.6, 7.2))):       # a feeler stirs, weakly
            w = window(t, a, b, 0.7, 1.0)
            pose[f'antenna_{side}_1'] = [40 - w * (26 + 4 * math.sin(9 * t)), -s * 35 * (1 - 0.5 * w), 0]
            pose[f'antenna_{side}_2'] = [45 - 18 * w, 0, 0]
        tr.pose(t, pose)
    held = r.model.world('body', CARRIED_GRIP, mo.pose_of(dict(body=[0, 0, 180], body_pos=lift)))
    return {'loop': True, 'animation_length': T, 'timeline': {'0': f'held {held[1]:.4f} {held[2]:.4f}'}, 'bones': tr.bones(tol=0.05)}


def answering(name, t, side='l'):
    """Lying on her back, this long (seconds) after she began to answer: her head lifts a little and the feeler nearest
    her rescuer reaches out to one of hers and lies against it, then both sink."""
    w = window(t, 0.0, ANSWER_SECONDS, 0.8, 1.2)
    pose = dict(folded(name), body=[0, 0, 180], body_pos=on_her_back(name, folded(name))['body_pos'])
    pose['head'] = [-12 + 18 * w, 0, 0]
    if (name, side) not in _ANSWERS:
        up = dict(pose, head=[6, 0, 0])
        start = [*pose[f'antenna_{side}_1'][:2], pose[f'antenna_{side}_2'][0]]
        _ANSWERS[name, side] = min((feeler_to(name, side, up, q, start, along) for q in her_feeler(name, side)[::2] for along in (0.55, 0.7, 0.85)),
                                   key=lambda a: _MISS[id(a)] + 0.01 * abs(a[f'antenna_{side}_1'][0]))
    stir = 4 * math.sin(7 * t) * w
    for bone, turn in _ANSWERS[name, side].items():
        pose[bone] = [a + (b - a) * w for a, b in zip(pose[bone], turn)]
    pose[f'antenna_{side}_1'][0] += stir
    return pose


_ANSWERS = {}
_MISS = {}


def her_feeler(name, side):
    """Places along the rescuer's feeler, still over the wounded one's head as she waits, in the wounded one's own frame
    (RescueGoal: she stands across her head, on the side of the answering feeler)."""
    m = -1 if side == 'l' else 1                # (on her back her left feeler is on the right)
    hers = 'l' if m == 1 else 'r'               # the one nearer the wounded one's jaws
    r = rig(name)
    pose = asking(name, 2.9)
    whip = [tuple(sum(q[d] for q in cs) / len(cs) for d in range(3)) for b, cs, _ in r.model.posed(mo.pose_of(pose))
            if b == r.model.plan.antennae[hers][1]]
    size = LENGTHS[name]
    return [(m * (ASK_AHEAD * size + z), y - 0.5, -HEAD_AHEAD * size - m * x) for x, y, z in whip[2:-1]]


def head_top(name, pose):
    """The highest point of her head in this pose, where her rescuer's feelers touch it."""
    at = -HEAD_AHEAD * LENGTHS[name]
    return max(q[1] for b, cs, _ in rig(name).model.posed(mo.pose_of(pose)) if b == 'head' and min(c[2] for c in cs) < at < max(c[2] for c in cs) for q in cs)


def laid_answer(name, side='l'):
    """Set down on her back, she answers her rescuer with this feeler (the game picks the one on her rescuer's side)."""
    tr = mo.Track(rig(name))
    n = round(ANSWER_SECONDS / 0.05)
    for i in range(n + 1):
        tr.pose(ANSWER_SECONDS * i / n, answering(name, ANSWER_SECONDS * i / n, side))
    return {'loop': 'hold_on_last_frame', 'animation_length': ANSWER_SECONDS, 'bones': tr.bones(tol=0.05)}


def laid_up(name):
    """From her back on to her legs: the gaster uncurls, she rolls over her side, the legs come out under her."""
    r = rig(name)
    tr = mo.Track(r)
    a, b = folded(name), dict(still_standing(name))
    n = round(UP_SECONDS / 0.04)

    def ease(u):
        u = max(0.0, min(1.0, u))
        return u * u * (3 - 2 * u)
    for i in range(n + 1):
        t = UP_SECONDS * i / n
        roll = 180 * (1 - ease((t - 0.2) / 0.75))
        pose = {}
        for bone in a:
            late = 0.45 if bone.startswith('leg_r') else 0.65 if bone.startswith('leg_l') or 'antenna_l' in bone else 0.3 if 'antenna' in bone else 0.1
            u = ease((t - late) / 0.7)              # (she rolls over her left side: those legs and that feeler come out last)
            pose[bone] = [x + (y - x) * u for x, y in zip(a[bone], b.get(bone, [0, 0, 0]))]
        under = window(t, 0.15, 1.1, 0.35, 0.35)    # (the feeler under her is laid back along her, off the floor)
        pose['antenna_l_1'] = [v + d * under for v, d in zip(pose['antenna_l_1'], UNDER)]
        lying = on_her_back(name, pose, roll)
        up = ease((t - 0.7) / 0.6)
        lying['body_pos'][1] *= 1 - up
        low = min(p[1] for bone, cs, _ in r.model.posed(mo.pose_of(lying)) if not r.model.is_antenna(bone) for p in cs)
        off = r.ground - 0.05 * (1 - up) - low
        lying['body_pos'][1] += off if off > 0 else off * up            # (her legs push her up, and she comes down with them)
        tr.pose(t, lying)
    return {'loop': 'hold_on_last_frame', 'animation_length': UP_SECONDS, 'bones': tr.bones(tol=0.05)}


UNDER = (40, -45, 0)


def still_standing(name):
    """Standing at rest: every foot where it stands."""
    r = rig(name)
    return dict(head=[0, 0, 0], **mo.stand(r, {})[0])


def carry_hurt_head(name):
    """The carrier's head turn that has it CARRY_HURT_HEAD nose down (each model's head has its own turn at rest)."""
    return CARRY_HURT_HEAD - rig(name).model.by['head'].get('rotation', [0, 0, 0])[0]


def stroking(t, T, side, much=1.0):
    """A feeler laid over her, stroking slowly (closes on itself every T)."""
    s = 1 if side == 'l' else -1
    ph = 0.0 if side == 'l' else 0.35
    return [-6 + 6 * much * math.sin(2 * math.pi * (2 * t / T + ph)), -s * (12 - 4 * math.sin(2 * math.pi * (t / T + ph))), 0]


def carry_hurt(name):
    tr = mo.Track(rig(name))
    T = 3.0
    for i in range(61):
        t = T * i / 60
        tr.pose(t, dict(head=[carry_hurt_head(name), 0, 0], **jaws(2),
                        **{f'antenna_{s}_1': stroking(t, T, s) for s in 'lr'}, **{f'antenna_{s}_2': [6, 0, 0] for s in 'lr'}))
    return {'loop': True, 'animation_length': T, 'bones': tr.bones(tol=0.05)}


def hurt_low(name):
    """How far the carrier's body goes down to lay one of its own size on the floor (units)."""
    r = rig(name)
    head = {'head': [carry_hurt_head(name), 0, 0]}
    lift = on_her_back(name, folded(name))['body_pos']
    held = r.model.world('body', CARRIED_GRIP, mo.pose_of(dict(body=[0, 0, 180], body_pos=lift)))
    jaw = r.model.world('carry', tuple(r.model.by['carry']['pivot']), mo.pose_of(head))
    return max(0.0, jaw[1] - held[1] - 0.25)


def hurt_down(name):
    """She bends her legs till the wounded one lies on the floor, and opens her jaws."""
    low = hurt_low(name)

    def body(t):
        w = window(t, 0.0, 99, 0.65)
        o = window(t, 0.6, 99, 0.3)
        return dict(body_pos=[0, -low * w, 0], head=[carry_hurt_head(name), 0, 0], **jaws(2 + 12 * o),
                    **{f'antenna_{s}_1': stroking(t, 3.0, s) for s in 'lr'}, **{f'antenna_{s}_2': [6, 0, 0] for s in 'lr'})
    made, miss = posed_clip(name, DOWN_SECONDS, body, gap=0.02, tol=0.02, frame=0.05)
    made['loop'] = 'hold_on_last_frame'
    return made, miss


FEELER_TURNS = ((-75, 70), (-85, 85), (-20, 95))    # how far a feeler turns at its base (up and down, in and out), and its whip


def feeler_to(name, side, body, point, start=(-40.0, 0.0, 40.0), along=1.0):
    """The feeler's turns (its base up and down, in and out; its whip) that put its tip as near this point as it goes in this
    pose of the body, the way nearest to start (along: not its tip but this share of the way along the whip)."""
    m = rig(name).model
    a1, a2 = m.plan.antennae[side]
    tip = _TIPS.setdefault((name, side, along), _tip(m, a2, along))

    def off(v):
        q = m.world(a2, tip, mo.pose_of(dict(body, **{a1: [v[0], v[1], 0], a2: [v[2], 0, 0]})))
        return ([a - b for a, b in zip(q, point)] + [0.004 * (a - b) for a, b in zip(v, start)]
                + [0.3 * (max(0.0, lo - a) + max(0.0, a - hi)) for a, (lo, hi) in zip(v, FEELER_TURNS)])
    out = 1 if side == 'l' else -1
    ways = [mo.least_squares(off, list(q), tol=1e-3, step=0.01)[0] for q in (start, (-40, 40 * out, 60), (20, -30 * out, 60), (20, 40 * out, 40))]
    v = min(ways, key=lambda v: mo.length(off(v)))
    out = {a1: [v[0], v[1], 0], a2: [v[2], 0, 0]}
    _MISS[id(out)] = mo.length(off(v)[:3])
    return out


_TIPS = {}


def _tip(model, bone, along=1.0):
    hinge = tuple(model.by[bone]['pivot'])
    far = sorted((q for b, cs, _ in model.cubes if b == bone for q in cs), key=lambda q: mo.length(mo.sub(q, hinge)))
    return far[-1] if along == 1.0 else min(far, key=lambda q: abs(mo.length(mo.sub(q, hinge)) - along * mo.length(mo.sub(far[-1], hinge))))


def asking(name, t, top=None):
    """Her body at this moment of hurt_ask, her feelers over a wounded one of her own size (top: how high her head is)."""
    near = window(t, 0.0, ASK_SECONDS, 0.6, 0.6)
    tap = max(window(t, a, b, 0.25, 0.25) for a, b in ASK_TAPS)
    wait = window(t, 1.9, 3.7, 0.4, 0.4)                        # still, her head a little lower, listening
    out = dict(head=[(-14 + 3 * tap + 2 * wait) * near, 0, 0], forebody=[3 * near, 0, 0], **jaws(-6 * near))
    if top is None:
        top = head_top(name, dict(folded(name), body=[0, 0, 180], body_pos=on_her_back(name, folded(name))['body_pos'], head=[6, 0, 0]))
    for s, m, ph in (('l', 1, 0.0), ('r', -1, 0.5)):
        up = 2.6 - 2.5 * tap * (0.5 + 0.5 * math.sin(2 * math.pi * (1.4 * t + ph)))           # one after the other, softly
        there = feeler_to(name, s, out, (m * 1.3, top + up, -ASK_AHEAD * LENGTHS[name]))
        out.update({b: [v * near for v in turn] for b, turn in there.items()})
    return out


def hurt_ask(name):
    """At her head: she bows, touches it with her feelers one after the other, waits for the answer, and touches it twice more."""
    return posed_clip(name, ASK_SECONDS, lambda t: asking(name, t, head_top(name, answering(name, t - ANSWER_AT))), gap=0.2, tol=0.02, frame=0.05)


def gland_dab(name):
    """The gland_dab clip and the worst miss of a planted foot (the reaching leg is not counted: it goes as near its
    target as it can)."""
    import groom_motion as gm
    r = rig(name)
    model = r.model
    tr = mo.Track(r)
    T = DAB_SECONDS
    half = T / 2
    k = gm.size(r)
    guess, worst = {}, 0.0
    n = max(2, round(T / FRAME))
    for i in range(n + 1):
        t = T * i / n
        side = 'l' if t < half else 'r'
        s = 1 if side == 'l' else -1
        u = (t % half) / half                       # each half: back to the gland, to the jaws, the dab
        reach_leg = f'{side}1'
        back = r.legs[f'{side}{GLAND_LEG}'].H       # toward the gland's opening behind the thorax: the leg goes as far back
        gland = (math.copysign(GLAND_OUT * k, back[0]), back[1] + GLAND_UP * (back[1] - r.ground), back[2])  # as it can, out and up (my pick)
        jaw = gm.jaw_point(model, s, k)(1.3)
        stance = r.stance(reach_leg)
        bow = gm.smooth(min(1.0, max(0.0, (u - 0.45) / 0.15))) * (1 - gm.smooth(max(0.0, (u - 0.92) / 0.08)))
        nib = 0.5 - 0.5 * math.cos(2 * math.pi * 3 * max(0.0, u - 0.6) / 0.32) if 0.6 <= u <= 0.92 else 0.0
        turn_to = gm.smooth(min(1.0, u / 0.15)) * (1 - gm.smooth(min(1.0, max(0.0, (u - 0.3) / 0.15))))
        body = {'forebody': [8 * bow, s * GLAND_TURN * turn_to, 0], 'head': [(22 + 5 * nib) * bow - 6 * (1 - bow), s * 10 * turn_to, 0],
                'mandible_l': [0, -14 * nib * bow, 0], 'mandible_r': [0, 14 * nib * bow, 0],
                'antenna_l_1': [24 * bow + 8 * max(0.0, math.sin(2 * math.pi * 4 * u)) * bow, 8 * bow, 0], 'antenna_l_2': [10 * bow, 0, 0],
                'antenna_r_1': [24 * bow + 8 * max(0.0, math.sin(2 * math.pi * 4 * u + math.pi)) * bow, -8 * bow, 0], 'antenna_r_2': [10 * bow, 0, 0]}
        gm.settle(r, body)
        # the reaching leg: to the gland (0 - 0.2), along to the jaws (0.2 - 0.4), held in them (0.4 - 0.5), then down
        if u < 0.2:
            f = gm.smooth(u / 0.2)
            target = gm.lerp(stance, gland, f)
            target = mo.add(target, (s * GLAND_SWING * k * math.sin(math.pi * f), 0.4 * k * math.sin(math.pi * f), 0))
        elif u < 0.4:
            f = gm.smooth((u - 0.2) / 0.2)
            target = mo.add(gm.lerp(gland, jaw, f), (s * GLAND_SWING * k * math.sin(math.pi * f), 0.3 * k * math.sin(math.pi * f), 0))
        elif u < 0.5:
            target = mo.add(jaw, (0, 0, -0.1 * k * math.sin(2 * math.pi * (u - 0.4) / 0.1)))
        elif u < 0.6:
            target = gm.lerp(jaw, stance, gm.smooth((u - 0.5) / 0.1))
        else:
            target = stance
        pose = mo.pose_of(body)
        turns = {}
        for key, leg in r.legs.items():
            aim = target if key == reach_leg else r.stance(key)
            # (the reaching leg solved from its standing turns each frame: from the last frame's it may flip its thigh
            # up over the back and stay flipped)
            if key == reach_leg:
                q, err = leg.reach(aim, pose, guess.get(key, (0.0, 0.0, 0.0, 0.0)), out=GLAND_CLEAR)  # (thigh kept out)
            else:
                q, err = leg.reach(aim, pose, guess.get(key, (0.0, 0.0, 0.0, 0.0)))
            guess[key] = q
            if key != reach_leg or u >= 0.6:
                worst = max(worst, err)
            for bone, turn in zip((leg.hip, leg.knee, leg.foot), leg.file_turns(q)):
                turns[bone] = turn
        tr.pose(t, dict(body, **turns))
    return {'loop': True, 'animation_length': T, 'bones': tr.bones(tol=0.05)}, worst


RESCUE = {'carried': carried, 'laid_answer_l': laid_answer, 'laid_answer_r': lambda name: laid_answer(name, 'r'), 'laid_up': laid_up, 'carry_hurt': carry_hurt, 'hurt_down': hurt_down,
          'hurt_ask': hurt_ask}


def rescue_clip(job):
    """One rescue clip (or gland_dab) of a model, checked: no planted foot off its place."""
    name, clip = job
    made = gland_dab(name) if clip == 'gland_dab' else RESCUE[clip](name)
    if isinstance(made, tuple):
        made, miss = made
        if miss > 0.05:
            raise ValueError(f'{name} {clip}: a planted foot misses its place by {miss:.3f}')
    return made


def rescue_clips(name):
    """M8 step 5: the rescue and the wound care (workers only: the queen is tended, never tends)."""
    return {clip: rescue_clip((name, clip)) for clip in (*RESCUE, 'gland_dab')}


def only_rescue(clips=None):
    """python tools/matabele_anims.py rescue [clip ...]: only the rescue clips (or these of them) made again, side by side, the rest of each file left as it is."""
    clips = clips or list(RESCUE)
    from concurrent.futures import ProcessPoolExecutor
    jobs = [(name, clip) for name in mm.MODELS for clip in clips]
    with ProcessPoolExecutor(6) as pool:
        made = dict(zip(jobs, pool.map(rescue_clip, jobs)))
    for name in mm.MODELS:
        path = os.path.join(mm.DRAFTS, 'animations', 'entity', f'{name}.animation.json')
        with open(path, encoding='utf-8') as f:
            data = json.load(f)
        mine = {'animations': {clip: made[name, clip] for clip in clips}}
        data['animations'].update(body_plan.load(name).animations_to_bones(mine)['animations'])
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(data, f, indent=1)
        print('wrote the rescue clips of', name)


# --- the attack, by where the termite is ---------------------------------------------------------------------------
# A Matabele grabs a termite in its jaws and stings it: the sting paralyses (real; Frank's raids bring the termites home
# alive and paralysed). The sting itself slides out of the gaster's tip only about a millimetre; a ponerine reaches its
# prey by bending, not by a long sting: the gaster swings forward and down under the body at its hinge behind the waist
# node (the helcium, the bend's biggest share), the node tilts a little, and the gaster's own plates telescope round
# the rest of the curl, so the sting comes forward between the legs to the prey held in the jaws under the head; the
# ant rises on its legs and leans over the prey to make room, the head bowed (2026-10-25, the user's report: the old
# curl stopped under the hind legs and never touched the termite).
#   attack_a  grab and sting: the jaws open wide, the ant lunges and snaps them shut on the prey, its feelers drumming
#             on it; it rises, bows its head and leans in as the gaster swings forward under it, the plates curling the
#             sting in last (the thrust), held there while the gaster pumps the venom, then pulled out and the gaster
#             swung back as the ant settles and lets go.
#   attack_b  a termite below, in a broken tunnel: the ant steps up to the edge, front feet over it onto the hole's
#             wall, dives nose down and bites into the hole, hauls the termite up to the rim (front feet back on top)
#             and stings it as in attack_a, two quick stabs, then lets go and steps back. A stiff 1-block ant cannot
#             reach far down, and a real Matabele does not sting down into a hole: it pulls the prey out first.
# Each worker's sting pose (where the body, the head and the gaster are with the sting in) was found by a search over
# the model: the gaster bent mostly at its hinge, nothing through anything, the feet planted, the sting's tip on a
# termite held where the jaws closed. (lift, lean, rear up, forebody, head, the node, the hinge, the plates): my picks.
STING_POSE = {'matabele_major': (1.1, -2.6, 1.0, -8.5, 49.4, 40.0, 79.3, 9.3),
              'matabele_minor': (0.7, -2.5, -0.6, -7.9, 54.1, 39.8, 80.0, 16.1)}
ATTACKS = ('attack_a', 'attack_b')
CHANNELS = ('lift', 'lean', 'pitch', 'fb', 'head', 'node', 'hinge', 'plates')
BITE = -10                  # the jaws shut on a termite (their tips crossing; -16 would shut them tip to tip)
CURL_IN = 85                # the gaster's plates curled tight while it swings under (degrees)


def tipped(pitch):
    """The rear tipped up by pitch degrees (the whole body turned nose down, the forebody turned back level)."""
    return {'body': [pitch, 0, 0], 'forebody': [-pitch, 0, 0]}


def attack(name, T, keys, tap=None, plates=None, rim=None, feet=None):
    """An attack from key frames, keys[channel] = [(time, value)]: the body raised and moved forward (lift, lean), the
    rear tipped up, the forebody and the head bowed, the gaster's three bends (the node, the hinge, the plates) and the
    jaws (open by); tap: (from, to) seconds the feelers drum on the prey; plates(t, at): the plates' bend worked out from
    the other channels (at(channel, t)), in place of key frames; rim: a hole ahead of this z (posed_clip)."""
    def at(c, t):
        if c == 'plates' and plates:
            return plates(t, at)
        return curve([(k, [x]) for k, x in keys.get(c, [(0, 0)])], t)[0]

    def body(t):
        pose = dict(tipped(at('pitch', t)), body_pos=[0, at('lift', t), at('lean', t)], head=[at('head', t), 0, 0],
                    petiole=[-at('node', t), 0, 0], gaster_front=[-at('hinge', t), 0, 0],
                    gaster_back=[-at('plates', t), 0, 0], **jaws(at('jaws', t)))
        pose['forebody'] = [pose['forebody'][0] + at('fb', t), 0, 0]
        return pose

    def antennae(t, pose):
        up = -0.45 * max(0.0, pose['head'][0] + pose['forebody'][0] + pose['body'][0])   # held up as the head bows,
        a = 0.0                                                                          # so they never dig in
        if tap and tap[0] <= t <= tap[1]:
            fade = min(1.0, (t - tap[0]) / 0.06, (tap[1] - t) / 0.06)
            a = 9 * fade * math.sin(2 * math.pi * 7 * (t - tap[0]))      # drumming on the prey, seven taps a second
        return {'antenna_l_1': [up + a, 0, 0], 'antenna_r_1': [up - a, 0, 0]}
    made, miss = posed_clip(name, T, body, feet_at=feet, antennae_at=antennae, smooth=0.08, rim=rim)
    if rim is not None:
        made['timeline'] = {'0': f'hole {rim:.3f}'}          # for the lab: past this z is a hole, not floor
    return made, miss


def attack_a(name):
    T = 1.2
    p = dict(zip(CHANNELS, STING_POSE[name]))

    def to_sting(c, shares, times=(0.0, 0.12, 0.22, 0.42, 0.56, 0.86, 1.0, T)):
        return [(t, p[c] * f) for t, f in zip(times, shares)]
    # rest, drawn back, the lunge and bite, rising, the sting thrust in, held (the venom pumped), pulled out, let go
    keys = {c: to_sting(c, [0, 0, 0.1, 0.75, 1.0, 1.0, 0.45, 0]) for c in ('lift', 'pitch', 'fb')}
    keys.update(
        node=to_sting('node', [0, 0, 0.1, 0.9, 1.0, 1.0, 0.4, 0]),           # the node tilts first,
        hinge=to_sting('hinge', [0, 0, 0.05, 0.75, 1.0, 1.0, 0.45, 0]),      # then the gaster swings on its hinge,
        lean=[(0, 0), (0.12, 0.6), (0.22, -1.2), (0.42, p['lean'] * 0.8), (0.56, p['lean']), (0.86, p['lean']),
              (1.0, p['lean'] * 0.5), (T, 0)],
        head=[(0, 0), (0.12, -10), (0.22, 10), (0.42, p['head'] * 0.8), (0.56, p['head']), (0.86, p['head']),
              (1.0, p['head'] * 0.45), (T, 0)],
        jaws=[(0, 0), (0.12, 26), (0.19, 26), (0.23, BITE), (1.0, BITE), (1.1, 4), (T, 0)],
        # the venom pumped: the plates squeeze in and out a little while the sting is in
        pump=[(0, 0), (0.56, 0), (0.64, 5), (0.71, 0), (0.78, 4), (0.86, 0), (T, 0)])

    def plates(t, at):
        # The plates curl the tip in tight while the gaster swings under (a long gaster held straight would dig into the
        # ground halfway), most when it hangs straight down, and straighten it forward into the prey at the end of the
        # swing (the thrust); the same on the way back.
        g = min(1.0, max(0.0, (at('node', t) + at('hinge', t)) / (p['node'] + p['hinge'])))
        return CURL_IN * math.sin(math.pi * g) ** 2 + p['plates'] * g ** 4 + at('pump', t)
    return attack(name, T, keys, tap=(0.22, 0.9), plates=plates)


def attack_b(name, dive=None, reach=None, bow=None, hauled=6.0, edge=-0.4, down=3.0):
    """A termite below, in a broken tunnel: the ant steps up to the edge, its front feet over it onto the hole's wall,
    and dives nose down (the whole stiff body turned down by dive degrees, leaning out by reach units, the head bowed
    by bow) to bite it; then hauls it up to the rim (hauled degrees still tipped) and stings it as in attack_a, two
    quick stabs, no time to pump; then lets go and steps back."""
    T = 1.0
    p = dict(zip(CHANNELS, STING_POSE[name]))
    d0, r0, b0 = DIVE[name]
    dive, reach, bow = (d0 if dive is None else dive), (r0 if reach is None else reach), (b0 if bow is None else bow)
    rim = min(f[2] for f in rig(name).model.foot_tips({}).values()) + edge   # the edge, just past its front feet
    # rest, drawn back, the dive and bite, a tug, hauled up with the gaster swung under, the sting in, two stabs, out,
    # let go
    times = (0.0, 0.08, 0.2, 0.28, 0.45, 0.5, 0.74, 0.82, T)

    def keyed(values):
        return list(zip(times, values))

    def to_sting(c, shares, extra=(0,) * 9):
        return keyed([p[c] * f + e for f, e in zip(shares, extra)])
    tip_down = (0, 0, dive, dive, hauled, hauled, hauled, hauled * 0.5, 0)
    out = (0, 0, reach, reach, reach, reach, reach, reach * 0.6, 0)
    swing = [0, 0, 0, 0, 0.9, 1, 1, 0.45, 0]
    keys = {'lift': to_sting('lift', swing),
            'pitch': to_sting('pitch', swing, tip_down),
            'fb': to_sting('fb', swing, tip_down),
            'node': to_sting('node', [0, 0, 0.1, 0.1, 0.95, 1, 1, 0.4, 0]),
            'hinge': to_sting('hinge', [0, 0, 0, 0.05, 0.9, 1, 1, 0.45, 0]),
            'lean': keyed([lv - o for lv, o in zip((0, 0.6, -1.2, -1.2, p['lean'] * 0.9, p['lean'], p['lean'],
                                                    p['lean'] * 0.5, 0), out)]),
            'head': keyed([0, -10, bow, bow, p['head'] * 0.9, p['head'], p['head'], p['head'] * 0.45, 0]),
            'jaws': [(0, 0), (0.08, 26), (0.17, 26), (0.21, BITE), (0.84, BITE), (0.92, 4), (T, 0)],
            'stab': [(0, 0), (0.5, 0), (0.55, -16), (0.6, 3), (0.65, -14), (0.7, 3), (0.74, 0), (T, 0)]}

    def plates(t, at):
        g = min(1.0, max(0.0, (at('node', t) + at('hinge', t)) / (p['node'] + p['hinge'])))
        return CURL_IN * math.sin(math.pi * g) ** 2 + p['plates'] * g ** 4 + at('stab', t)
    r = rig(name)

    def feet(t):
        # the step up to the edge as it dives, by tripods (L1 R2 L3, then R1 L2 R3), the front feet over the edge and
        # down onto the hole's wall, back up onto its rim with the prey; and the same step back as it lets go
        if t <= 0.04 or t >= 0.96:
            return None
        placed = {}
        for k in r.legs:
            first = k in ('l1', 'r2', 'l3')
            on, off = (0.04, 0.12) if first else (0.09, 0.17)
            back_on, back_off = (0.82, 0.89) if first else (0.88, 0.95)
            if t < 0.5:
                g = min(1.0, max(0.0, (t - on) / (off - on)))
                stepping = on < t < off
            else:
                g = 1.0 - min(1.0, max(0.0, (t - back_on) / (back_off - back_on)))
                stepping = back_on < t < back_off
            g = g * g * (3 - 2 * g)
            x, y, z = r.stance(k)
            arc = 1.2 * math.sin(math.pi * g) if stepping else 0.0
            if k not in ('l1', 'r1'):
                placed[k] = (x, y + arc, z - reach * g)
                continue
            # a front foot: down onto the hole's wall for the dive, back up onto the rim as the prey is hauled up
            up = min(1.0, max(0.0, (t - (0.3 if first else 0.34)) / 0.07))
            up = up * up * (3 - 2 * up)
            wall = (x, y - down, rim - 0.15)
            top = (x, y, rim + 0.5)
            dest = tuple(a + (b - a) * up for a, b in zip(wall, top))
            lift = 1.5 * math.sin(math.pi * up) if 0.0 < up < 1.0 else 0.0
            placed[k] = (x, y + (dest[1] - y) * g + arc + lift, z + (dest[2] - z) * g)
        return placed
    return attack(name, T, keys, tap=(0.2, 0.78), plates=plates, rim=rim, feet=feet)


# attack_b for each worker: how far it tips nose down into a broken tunnel (degrees), leans out over the edge (model
# units, the step it takes up to it) and bows its head as it bites: my picks, the jaws as deep in as the legs allow.
DIVE = {'matabele_major': (25.0, 5.5, 20.0), 'matabele_minor': (25.0, 5.5, 20.0)}


# --- dying --------------------------------------------------------------------------------------------------------
# A dying insect's legs kick, then give way and fold in as its muscles go (dead insects lie with the legs curled in),
# the jaws gape, the gaster jerks under once (the sting reflex), then the body settles on the ground: the gaster lies
# flat and the head tips back onto its jaws (the long jaws reach the ground below the body), the antennae and the head droop to
# the ground. Played once (the game holds the last frame). The game's renderer tips every dying mob onto its side on
# top of the clip, so the clip itself does not; the pose viewer shows the tip as the game does.
DEATH_SECONDS = 1.4


def death(name):
    r = rig(name)
    T = DEATH_SECONDS
    hip = r.legs['l2'].H[1]
    pos = [(0, [0, 0, 0]), (0.35, [0, 0.25, 0]), (0.9, [0, -hip, 0]), (T, [0, -hip, 0])]
    fb = [(0, [0, 0, 0]), (0.15, [-6, 0, 0]), (0.35, [-2, 0, 0]), (0.9, [-6, 0, 0]), (T, [-7, 0, 0])]
    hd = [(0, [0, 0, 0]), (0.15, [-6, 0, 0]), (0.35, [0, 3, 0]), (0.9, [-14, 5, 0]), (T, [-15, 6, -4])]
    jw = [(0, [0]), (0.12, [20]), (0.4, [20]), (0.9, [4]), (T, [2])]
    cu = [(0, [0]), (0.2, [30]), (0.45, [10]), (0.9, [-18]), (T, [-20])]

    def body(t):
        return dict(body_pos=curve(pos, t), forebody=curve(fb, t), head=curve(hd, t), **jaws(curve(jw, t)[0]),
                    **gaster(curve(cu, t)[0], name))

    # The feet: two quick kicks by tripods (lifted and thrown forward or back), then drawn in toward the body and up
    # as the legs fold (the front legs only half in, still reaching forward); one hind leg twitches late.
    fold_in, fold_up = 0.9, 0.15 * hip

    def feet(t):
        out = {}
        for k in r.legs:
            x, y, z = r.stance(k)
            tri = k in ('l1', 'r2', 'l3')
            kick = [(0, [0]), (0.08 if tri else 0.16, [0]), (0.15 if tri else 0.23, [1]), (0.24 if tri else 0.32, [0])]
            lift = curve(kick, t)[0]
            fold = curve([(0, [0]), (0.35, [0]), (1.0, [1])], t)[0]
            if k == 'r3':
                fold -= 0.35 * curve([(0, [0]), (1.1, [0]), (1.2, [1]), (1.32, [0])], t)[0]
            front = k[1] == '1'                 # the front legs stay reaching forward, the others fold in
            fx = x * (1 - (1 - fold_in) * fold * (0.5 if front else 1))
            fz = z * (1 + (0.08 if front else -0.15) * fold) + (0.8 if int(k[1]) < 3 else -0.8) * lift
            out[k] = (fx, r.ground + 0.6 * hip * lift + fold_up * fold, fz)
        return out

    def antennae(t, pose):
        down = curve([(0, [0]), (0.4, [0]), (1.1, [1])], t)[0]
        out = {}
        for side in ('l', 'r'):
            a1, a2 = r.model.plan.antennae[side]
            base = ground_angle(r, side, 0, 20, 0.1, pose)
            out[a1] = [base * down + curve([(0, [0]), (0.1, [-14]), (0.3, [4]), (0.4, [0])], t)[0], 0, 0]
            out[a2] = [20 * down, 0, 0]
        return out

    return posed_clip(name, T, body, feet, antennae)


# --- carrying termites --------------------------------------------------------------------------------------------
# Played on the head over a walk (the body plan's head player), like the harvester's carry: a major's stack of
# paralysed termites held crosswise in the jaws opened a little wider round it, the head raised so the stack clears the
# ground; carry_small, a minor's (or a major's with one or two): the jaws nearly shut on them, the head less raised. The
# antennae still sweep the trail, as low as the raised head lets them.
CARRY = {'carry': dict(head=-18, jaws=6), 'carry_small': dict(head=-9, jaws=-9)}


def carry(name, clip):
    r = rig(name)
    c = CARRY[clip]
    tr = mo.Track(r)
    trail_antennae(tr, r, WALK_SECONDS, extra={'head': [c['head'], 0, 0]})
    out = tr.bones(tol=0.1)
    out.update(still(head=[c['head'], 0, 0], **jaws(c['jaws'])))
    return {'loop': True, 'animation_length': WALK_SECONDS, 'bones': out}


# --- feeling a wall ahead (climbing, 2026-10-23) --------------------------------------------------------------------
# An ant walking up to a wall touches it with its antennae before its head gets there and lifts its head a little, then
# climbs. The walk's antennae reach low and far ahead over the trail (past the jaws), so walking up to a wall the
# major's went into the stone (tools/matabele_climb.py found it, up to 0.09 blocks); here they are raised in a V, the
# whip bent up, the tips reaching just past the jaws, and they tap the wall ahead in turn (left, then right, twice a
# second). Played by the head's own player at the foot of a wall until the body stands up it (in the game the
# Matabele's entity would pick it there, as the carry is picked; the climbing preview shows where).
CLIMB_FEEL = dict(scape=-60.0, out=25.0, whip=-15.0, tap_scape=12.0, tap_whip=10.0, head=-5.0, seconds=1.0)


def climb_feel():
    c = CLIMB_FEEL
    T = c['seconds']
    out = {'head': keys([(0, [c['head'], 0, 0])])}
    for side, start, sy in (('l', 0.05, 1), ('r', 0.55, -1)):
        a1, a2 = f'antenna_{side}_1', f'antenna_{side}_2'
        rest1, rest2 = [c['scape'], -sy * c['out'], 0], [c['whip'], 0, 0]
        tap1, tap2 = [c['scape'] + c['tap_scape'], -sy * c['out'], 0], [c['whip'] + c['tap_whip'], 0, 0]
        out[a1] = keys([(0, rest1), (start, rest1), (start + 0.12, tap1), (start + 0.25, rest1), (T, rest1)])
        out[a2] = keys([(0, rest2), (start, rest2), (start + 0.12, tap2), (start + 0.25, rest2), (T, rest2)])
    return {'loop': True, 'animation_length': T, 'bones': out}


def animations(name):
    clips = {}
    clips.update(walk_clips(name))
    clips['idle'] = {'loop': True, 'animation_length': IDLE_SECONDS, 'bones': idle(name)}
    for clip, make in (('attack_a', attack_a), ('attack_b', attack_b), ('death', death)):
        if clip in ATTACKS and name not in STING_POSE:      # the queen does not fight yet (her sting comes with 2e)
            continue
        made, miss = make(name)
        if miss > 0.05 and clip != 'death':
            raise ValueError(f'{name} {clip}: a planted foot misses its place by {miss:.3f}')
        clips[clip] = made
    if name != mm.QUEEN:                                    # a queen never carries prey (her workers feed her)
        for clip in CARRY:
            clips[clip] = carry(name, clip)
        clips.update(clamp_clips(name))                     # M8 step 2c: a termite soldier clamped on a leg
    clips['climb_feel'] = climb_feel()
    clips.update(rest_clips(name))                         # M8 step 3Q: naps and cleaning
    if name != mm.QUEEN:
        clips.update(rescue_clips(name))                   # M8 step 5: carried home, and treating a wound
    return {'format_version': '1.8.0', 'animations': clips}


def write(name, data):
    """Writes a model's clip file next to its draft model, the clips renamed to its bone names by its body plan."""
    path = os.path.join(mm.DRAFTS, 'animations', 'entity', f'{name}.animation.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(body_plan.load(name).animations_to_bones(data), f, indent=1)
    print('wrote', os.path.relpath(path, mm.mod_paths.PROJECT))


# --- the pose viewer page ------------------------------------------------------------------------------------------
# python tools/ant_pose_viewer.py matabele: every clip playing side by side, the major and the minor at their sizes
# (the minor drawn 0.455 / 0.95 of the major, the anim lab's starting sizes, still the user's to pick), the walks at a
# raid column's speeds, the attack's two ways, dying with and without the game's tip-over, and the carries with
# paralysed termites in the jaws (drawn by the page only: in the game the load is drawn at the jaws by the game).
MINOR_SIZE = lab.RENDER_SCALE['matabele_minor'] / lab.RENDER_SCALE['matabele_major']
QUEEN_SIZE = lab.RENDER_SCALE['matabele_queen'] / lab.RENDER_SCALE['matabele_major']
TERMITE = dict(length=7.0, thick=1.9)       # a Macrotermes worker in the major's units: 0.3 of its body long (real)
TERMITE_BODY, TERMITE_HEAD = '#eadcb8', '#b06a26'


def termites(name, count):
    """Paralysed termites held crosswise at the jaws' tips (the carry socket), in the model's units: in rows of two, one
    row under the other, the heads to alternate sides, as Matabele majors carry them (up to about 10, Frank)."""
    piv = next(b['pivot'] for b in rig(name).model.bones if b['name'] == 'carry')
    k = 1.0 / MINOR_SIZE if mm.MODELS.get(name) else 1.0
    body, w = TERMITE['length'] * 0.82 * k, TERMITE['thick'] * k
    head = TERMITE['length'] * 0.18 * k
    cubes = []
    for i in range(count):
        row, col = divmod(i, 2)
        x0 = piv[0] - (body + head) / 2
        y0 = piv[1] - w * 0.6 - row * w           # the rows hang below the jaws' tips
        z0 = piv[2] - w / 2 + ((col - 0.5) * w if count > 1 else 0)
        right = i % 2 == 1
        cubes.append({'origin': [x0 + (head if right else 0), y0, z0], 'size': [body, w, w], 'colour': TERMITE_BODY})
        cubes.append({'origin': [x0 if right else x0 + body, y0 + w * 0.1, z0 + w * 0.1], 'size': [head, w * 0.8, w * 0.8],
                      'colour': TERMITE_HEAD})
    return {'bone': 'carry', 'cubes': cubes}


def clinging(name, leg):
    """A termite soldier clinging at the knee of this leg (the page draws it; in the game it is the soldier itself):
    its head clamped on, its body hanging out from the leg."""
    bone = body_plan.load(name).to_bone.get(f'leg_{leg}_lower', f'leg_{leg}_lower')
    piv = next(b['pivot'] for b in rig(name).model.bones if b['name'] == bone)
    out = 1 if leg[0] == 'l' else -1
    k = 1.0 / MINOR_SIZE if mm.MODELS.get(name) else 1.0
    head, body = 2.2 * k, 4.5 * k
    x0 = piv[0] + out * 0.4 * k
    cubes = [{'origin': [x0 if out > 0 else x0 - head, piv[1] - head * 0.7, piv[2] - head / 2], 'size': [head, head * 0.8, head],
              'colour': TERMITE_HEAD},
             {'origin': [x0 + head if out > 0 else x0 - head - body, piv[1] - head * 0.8, piv[2] - head * 0.35],
              'size': [body, head * 0.6, head * 0.7], 'colour': TERMITE_BODY}]
    return {'bone': bone, 'cubes': cubes}


def viewer_bones(name):
    """The draft model's bones for the page, each box with a flat colour (the average of its painted faces)."""
    geo = json.load(open(os.path.join(mm.DRAFTS, 'geo', 'entity', f'{name}.geo.json'), encoding='utf-8'))
    bones = geo['minecraft:geometry'][0]['bones']
    colours = iter(lab.Model(name).cubes)
    for b in bones:
        for c in b.get('cubes', []):
            faces = list(next(colours)[2].values())
            c['colour'] = '#%02x%02x%02x' % tuple(round(sum(f[i] for f in faces) / len(faces)) for i in range(3))
    return bones


def viewer_data(entry):
    """The page's data in ant_pose_viewer.py's format; entry(name, note, bones, bps, model) makes one option."""
    out = {'title': 'Matabele pose viewer', 'scale': lab.RENDER_SCALE['matabele_major'], 'view': 1.6,
           'intro': 'The Matabele ant: the major, the smaller minor and the queen, every clip '
                    'playing side by side on a floor with a block grid; behind them, each climbing a stone pillar.',
           'models': {n: viewer_bones(n) for n in MODELS}, 'anims': []}
    for name in MODELS:
        minor = mm.MODELS.get(name, False)
        queen = name == mm.QUEEN
        who = 'Queen' if queen else 'Minor' if minor else 'Major'
        model = lab.Model(name)
        with open(os.path.join(mm.DRAFTS, 'animations', 'entity', f'{name}.animation.json'), encoding='utf-8') as f:
            clips = json.load(f)['animations']
        body_blocks = model.length * model.blocks_per_unit
        plan = body_plan.load(name)
        head = {plan.to_bone.get(r, r) for r in plan.head_player}

        def add(label, note, bones, bps=None, **more):
            e = entry(f'{who}: {label}', note, bones, bps, model)
            e.update(model=name, **more)
            if minor:
                e['size'] = round(MINOR_SIZE, 4)
            elif queen:
                e['size'] = round(QUEEN_SIZE, 4)
            out['anims'].append(e)

        def over_walk(walk, carry_clip):
            return dict({b: c for b, c in clips[walk]['bones'].items() if b not in head}, **clips[carry_clip]['bones'])

        add('standing', 'feelers searching, the head turning a little, the jaws working once, the gaster breathing',
            clips['idle']['bones'])
        for clip, bl, label, words in (
                ('walk_slow', 1.0, 'slow walk', '1 body length a second: short strides, a looser tripod'),
                ('walk', 2.5, 'walk', '2.5 body lengths a second'),
                ('walk_fast', 4.5, 'fast walk', 'a raid column, 4.5 body lengths a second: long strides')):
            add(label, words + '; the feelers low, sweeping the scent trail', clips[clip]['bones'], bl * body_blocks)
        add('turning', 'stepping round to the right on the spot, 40 degrees a step cycle', clips['turn_r']['bones'])
        if 'walk_clamped_l2' in clips:                  # M8 step 2c (the workers; the soldier is drawn by the page only)
            add('dragging a clamped soldier', 'a termite soldier clamped on the left middle leg: that leg held stiff out to '
                                              'the side, the five others stepping short and slow, the body low, turned to it',
                clips['walk_clamped_l2']['bones'], 0.4 * body_blocks, load=clinging(name, 'l2'))
            add('twisting to bite it', 'standing, it swings round and down to the soldier on its left leg, snaps at it '
                                       'twice and pulls, then straightens', clips['clamp_twist_l']['bones'],
                load=clinging(name, 'l2'))
        if 'attack_a' in clips:                         # the workers only (the queen does not fight yet)
            add('attack A', 'grab and sting, a termite in front: lunges, the jaws snap shut on it, it rises and bows, '
                            'the gaster swings forward under it and the sting goes in, held while the venom is '
                            'pumped, then out and let go', clips['attack_a']['bones'], once=0.6)
            add('attack B', 'a termite below in a broken tunnel: steps to the edge, dives nose down and bites into the '
                            'hole, hauls it up to the rim and stings it, two quick stabs, lets go and steps back',
                clips['attack_b']['bones'], once=0.6)
        add('dying, as the game tips it', "the clip with Minecraft's own tip-over of a dying mob onto its side "
                                          '(about its middle, at the floor)', clips['death']['bones'], once=2.0, tip=True)
        add('dying, no tip-over', 'the clip alone: kicks, the legs giving way, the body settling on the ground',
            clips['death']['bones'], once=2.0)
        if queen:
            pass                                                # she carries nothing
        elif minor:
            add('carrying one termite', 'a minor with its one: the head a little raised, the jaws nearly shut',
                over_walk('walk_fast', 'carry_small'), 4.5 * body_blocks, load=termites(name, 1))
        else:
            add('carrying a stack', 'six termites crosswise in the jaws, opened a little round them, the head raised',
                over_walk('walk', 'carry'), 2.5 * body_blocks, load=termites(name, 6))
            add('carrying two', 'only two: the jaws nearly shut, the head a little raised, as a minor carries',
                over_walk('walk', 'carry_small'), 2.5 * body_blocks, load=termites(name, 2))
        # The climbing course (2026-10-23, tools/matabele_climb.py): the game's climbing maths worked out tick by tick.
        course = matabele_climb.viewer_course(name)
        course.update(feel=clips['climb_feel']['bones'], lane=-1 if queen else 1 if minor else 0)
        add('climbing', 'the slow walk, 1 body length a second, up a 3-block pillar, over the top edge, along the top, '
                        "head first down the far side and round the corner at its foot (the game's climbing maths; "
                        'the buttons under the scene pick the gaster and the antennae versions)',
            clips['walk_slow']['bones'], climb=course, tips={})
    return out


if __name__ == '__main__' and sys.argv[1:2] == ['rescue']:
    only_rescue(sys.argv[2:])
elif __name__ == '__main__':
    mm.write_drafts()
    for model in MODELS:
        write(model, animations(model))
