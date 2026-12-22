"""
Body plans (2026-10-18, the animation engine upgrade review's B1, M3): one small file per model that says what its
parts are, so every tool and the game read the parts from it instead of guessing from bone names.

The files are <mod>/src/main/resources/assets/<mod name>/body_plans/<model>.json, in the mod that holds the model
(tools/mod_paths.py finds it; the game reads the same files), each mod's plans listed in its own index.json. Each has:
  bones     the rename table: each part's ROLE name (left, used by the tools' code and every other section of the
            file) and the BONE name it has in the model (right). Today both are the same (the placeholder models'
            names); when the user's Blockbench model arrives with its own names, only the right-hand side changes and
            nothing else breaks. (The role names are temporary too, but they live only in code, so they never need to
            match anything the user makes.)
  legs      each leg's key (side l or r, then its pair counted from the front: l1 is the front left leg) and its bones
            from the body outward: hip, knee, foot (the motion library's legs have these three joints; a model with
            more bones a leg would list them here too, and the motion library would learn to bend them).
  head      the head bone; jaws; antennae (each a chain from the socket outward); sockets (empty bones that mark a
            place: carry, where a load is held in the jaws).
  head_player  the bones the head's player owns (the head, the jaws, the antennae, the load's place); every other
            bone belongs to the body's player (entity/body/AntAnimationController).
  spine     the pieces behind the thorax that follow the path (entity/body/Spine, 2026-10-18, M4): front to back,
            each lies the way the path lay under it, bending over edges, up walls and round turns. A piece: its joints
            (bones that bend for it, each with its share of the bend; an ant's waist is one piece of three joints, the
            petiole, postpetiole and gaster joint, with the gaster behind them), "hinge" where its first joint is,
            "from" and "to" where the piece itself lies (model units behind the body's middle), and the most it may
            bend, "max_pitch" (up and down) and "max_yaw" (sideways), in degrees (a real joint's reach: written by
            hand). A termite's soft abdomen is one piece per segment (abdomen, abdomen_2, ... in a chain), each
            of one joint. Optional "max_up" and "max_down" (2026-10-24, the Matabele queen's long gaster, plate by
            plate): the most it may rise (at an inside corner) and droop (over an outside edge) when the two differ.
  climb     the numbers the climbing body needs (entity/body/EdgeOver, the spine, the renderer): how far the front feet
            reach ahead of the middle and the hind feet behind it (the walk's average stance), how far the body's front
            and rear ends reach (front_end, rear_end), the tightest curve the path takes (tightest_curve), and where
            approved by eye the wall lift and push (lift, into_wall, in blocks before the drawn scale; without them the
            game works them out from the ends and the hitbox).
  approved  numbers the user has approved in-game (keys like "climb.front_feet" or "spine.0.from", and why): `measure`
            keeps them and only says what measuring would give.
  hand_set  numbers set by hand, not approved yet (the same keys, and why; 2026-10-23, the Matabele's gaster start,
            where the measuring rule does not fit the body): kept by `measure` like the approved ones.
  forebody  the bone that carries the thorax, the head and the legs (it sways with the stride).
  root      the bone that holds everything (the body's rise and fall goes there).
  family    (animals, the Animal Maker Engine 2026-11-19, docs/ANIMAL-MAKER-ENGINE.md) the body family it belongs to
            (four_legged_long_body: the monitor, the crocodile); a plan with a family is an animal's, read by the
            measuring course (tools/body_course.py), and has no climb or spine numbers to measure.
  chain     (animals) the body's bones from the head to the tail tip, each the next one along: the course checks the
            seams and bends between neighbours.
            Families so far (2026-11-20, step A): four_legged_long_body, hopper, fish, crab, shell; the course picks its
            scene set by the family (tools/body_course.py, FAMILY_SETS).
  soft      (2026-12-12, docs/plans/soft-spine.md) the joints whose boxes bend like a hose where they would hinge apart and
            crack: {bone: how far either side of its pivot it blends with its parent, model px}. Drawn by the game
            (client/SoftMesh) and the viewer pages (tools/soft_joints.py has the rule). Keep it short of the pivots of the
            legs and whatever else hangs from the two bones, or they come loose.
  course    (animals; the Animal Maker Engine step A, 2026-11-20) its entries on the measuring course, one per course
            animal (usually one, named as the plan; the crocodile's young are entries of its plan): "id" (summon id),
            "data" (summon data: its size fixed), "walk" and "dash" (the speeds its goals send it at), "bpt" (blocks a
            tick at speed 1.0, measured on the course), optional "setup" (camera commands before each scene).
  checks    (animals; step A) what the one offline checker (tools/clip_check.py) needs to know about the animal, so the
            checker never names one. The game does not read it (it keeps its own copies of these numbers in Java for
            now; the game could read them from here later). Every key is optional:
              px            a model pixel in blocks in the game, a grown animal of size 1 (also game_compare.py's --px)
              controller    the Java file whose body controller sets GeckoLib's blend length between clips (read from
                            it: "new SteadyController<>(this, "body", N" or a constant it names)
              animations    the animation file's name when it is not the model's
              water, dig, air, perch  clip names or patterns played in open water, digging, open air (no ground
                            checks) or perched on a horizontal branch bar (others are on land); a move with its own
                            scene in its notes (step, water) is judged against that scene
              perch         {"y": 0.0, "r": 2.0, "z": 0.0} horizontal branch bar for perch clips (top at y, radius r)
              wing_wave     [clip, ...] flapping flight clips whose wing chains should whip/trail cleanly outward
              wing_tuck_ok  clips whose wings fold tightly into the flanks on purpose (skips wing-body clip check)
              surface       open water's surface over the model's floor when it floats (model px)
              float_depth   how far the feet line hangs under the surface afloat (a move's end height is judged by it)
              surface_marks the points judged against the water's surface: {"label", "bone", "at": [x, y, z]} a point
                            on a bone, or {"label", "prefix", "edge": "top"|"low"} the top or the lowest of the bones
                            starting with the prefix
              dig_marks     the same against the ground, for digging clips
              hinge         trunk joints the game turns on their outer edge: {"bones", "top", "bottom"} (y of each)
              tail_drag     a tail dragged after the hips on moves with a path, as the game's TailDrag: {"from" (the
                            chain's first tail bone), "root", "axis" (its middle line's height), "r0", "r1" (its
                            radius at base and tip), "link" (joint spacing), "sag", "float" (under the surface afloat)}
              on_ground     {clip: [[from, to], ...]} the parts of a clip (0 to 1) meant on the ground (others fly)
              flight        {clip: [launch, land]} a thrown clip: the game throws the body on Minecraft's gravity
              feet_parts    bone name parts of feet, toes or claws allowed to graze 1.05 px into the ground
              feet_reach_down  how far the game sets a standing foot down by itself (px)
              feet_free     clips whose feet may leave the ground on purpose (the highest-foot check skips them)
              feet_up_ok    {clip pattern: [foot keys] or "*"}: the feet a clip holds up on purpose (a death on its
                            back, a rear, a hop, a swiping paw); every other still foot over the ground is flagged
              tuck_ok       clips whose limbs tuck into the body on purpose (the knee and elbow check skips them)
              body_bones    the torso's bones: knees and elbows (each leg's middle bone) are judged against their boxes
              hide_in, hidden_at_rest  parts that must hide inside body_bones and hide_in at rest (a shut mouth)
              skip_bones    bones not judged (a carried prey)
              held          (a prey animal, 2026-11-22) how it is drawn in a hunter's jaws: {"px" (blocks a model pixel
                            on a grown one), "middle" (its body's middle height), "centre_z" and "half" (its body's
                            middle along it and half its length), "thick" (flank to flank); model px}
              carry         (a hunter that carries its catch in its jaws, 2026-11-22) {"bone" (where between its teeth),
                            "jaw", "grip_ahead" (px ahead of the jaw's hinge), "grip_reach" (how far toward an end the
                            grip can sit, a part of half the catch's length), "slant" (degrees the long end sweeps back),
                            "jaw_fill" (the gap a part of the catch's thickness), "jaw_min", "jaw_max", "jaw_other"
                            (degrees; a catch with no "held"), "swallow_under" (blocks long: shorter catches are mostly
                            swallowed at once), "swallow_chance", "ground_clips" ({clip: px ahead of its middle}:
                            clips in which the catch lies flat on the ground there, under its jaws, as it eats)};
                            the game reads these same numbers
                            (savanna animal/HeldCatch) and clip_check.py --hold draws the catch from them
              jaw           {"bone", "flag_below"}: the jaw's least opening (under it: teeth through the jaw)
              reach         [{"clip", "bone", "past_z", "past_label", "label"}]: how far a part reaches past a point
              walks         {clip: px a second}: a walk's planted feet should slide back at it; or "walk_clips" (clips
                            whose own "stride" note gives it)
              switches      [[from, to], ...] the clip changes the game makes (patterns; a sized move changes into the
                            same size's next move): GeckoLib's blend between them is checked
              wave          [clip, ...] swimming clips whose body chain should wave: each piece's sideways swing and
                            when it peaks (growing to the tail, running back along it; step C, 2026-11-20)
  verify    (animals; 2026-11-21) what tools/verify_animal.py needs beyond the rest of the plan; every key optional:
              models        more models its clips play on (the young: ["crocodile_teen"])
              films         its frame films (paths from the project folder), in place of tools/film/<animal>_frames.film
                            and tools/film/<animal>_*_frames.film
              compare       {"version", "film", "shots"}: its newest approved workshop version and the film scene (a
                            still animal, film:none) whose shots game_compare.py lays beside it
              drawn_ahead   {"find": a pattern whose one group is the number, "java": a file (default the
                            controller)}: how far toward its head the game draws its model (px), read from the Java
                            (clip_check.py --pair, tools/spots.py report); never a copy of the number
  spots     (a prey; the Motion Studio phase 3, 2026-11-26) where a hunter grips it, read by tools/spots.py (its top
            comment explains "skin", "clips" and "at"; the table it writes, assets/<mod>/spots/<animal>.json, is what
            the game reads) and "pairs": the holds the game makes on it (which holder clip goes with which of its
            clips and spots, at which size: the game picks a holder's clip by them; "together": the two clips start
            on one tick and play on one clock), checked by clip_check.py --pair
  holds     (a holder) the clips it grips with and the tick each bites, and its "jaw" bone (tools/spots.py)
  duets     (synchronized two-animal play/social duets, 2026-11-28; tools/duets.py, clip_check.py --duet) named
            duets choreographed in one shared stage frame: partner, clip_a, clip_b (each carrying a "stage root ..."
            timeline note), size_a, size_b, arena_radius, water_ok, entry_clip, exit_clip, soft_bones, and beats.

Inside the tools everything works in role names: a model read from the game's geo file has its bones renamed to their
roles as it is read (Plan.model_to_roles), clips read from the game's animation file the same (Plan.clip_to_roles),
and clips are renamed back to bone names just before they are written (Plan.clip_to_bones).

Run from the project folder:
  python tools/body_plan.py check            every plan against its model: every bone named exists, no bone left out
  python tools/body_plan.py new <model>      a starter plan for a model whose bones follow the placeholder names
  python tools/body_plan.py rename-test      proves a model with other bone names reads, checks and walks the same
  python tools/body_plan.py measure <model>  (or all) works out its climb and spine numbers from the model and writes them
  python tools/body_plan.py boxes            every model's boxes, slanted boxes and bones against the box budget
                                             (docs/plans/model-workshop.md, step 2; it warns, it never fails)
"""
import json, math, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
PROJECT = os.path.normpath(os.path.join(HERE, '..'))
sys.path.insert(0, HERE)
import mod_paths  # noqa: E402  (which mod holds each model: tools/mod_paths.py)


def assets(model):
    """The assets folder of the mod holding a model."""
    return mod_paths.model_assets(model)


def plans_folder(mod):
    return os.path.join(mod_paths.assets(mod), 'body_plans')


def index_path(mod):
    """A mod's list of plans (the game cannot list a folder inside the mod)."""
    return os.path.join(plans_folder(mod), 'index.json')


def plan_mods():
    """The mods that have body plans."""
    return [mod for mod in mod_paths.SEARCH if os.path.exists(index_path(mod))]


def draft_index(mod):
    """A mod's list of draft plans (models not in the game yet, tools/mod_paths.py), checked like the others."""
    return os.path.join(mod_paths.draft_assets(mod), 'body_plans', 'index.json')


def all_plans(drafts=True):
    """Every plan listed in every mod's index.json (and its drafts' index.json), as (model, mod)."""
    out = [(model, mod) for mod in plan_mods() for model in json.load(open(index_path(mod), encoding='utf-8'))['plans']]
    for mod in mod_paths.SEARCH if drafts else ():
        if os.path.exists(draft_index(mod)):
            out += [(model, mod) for model in json.load(open(draft_index(mod), encoding='utf-8'))['plans']]
    return out


class Plan:
    def __init__(self, data):
        self.data = data
        self.model = data['model']
        self.to_bone = dict(data.get('bones', {}))       # role -> bone (none: a problem, game_read_problems)
        self.to_role = {b: r for r, b in self.to_bone.items()}
        self.legs = {k: list(v) for k, v in data.get('legs', {}).items()}
        self.wings = {k: list(v) for k, v in data.get('wings', {}).items()}
        self.root = data.get('root', 'body')
        self.forebody = data.get('forebody', 'forebody')
        head = data.get('head', {})
        self.head = head.get('bone', 'head')
        self.jaws = list(head.get('jaws', []))
        self.antennae = {k: list(v) for k, v in head.get('antennae', {}).items()}
        self.sockets = dict(head.get('sockets', {}))
        self.head_player = list(data.get('head_player', []))
        # The spine: the pieces behind the thorax, front to back (an old plan's "waist" is one piece)
        pieces = data.get('spine') or ([{'joints': data['waist']}] if data.get('waist') else [])
        self.spine = [dict(p, joints=[(j['bone'], j['share']) for j in p['joints']]) for p in pieces]
        self.waist = self.spine[0]['joints'] if self.spine else []     # the first piece's joints (the sway goes there)
        self.climb = dict(data.get('climb', {}))
        self.approved = set(data.get('approved', {}).get('keys', []))
        self.hand_set = set(data.get('hand_set', {}).get('keys', []))
        self._leg_by_bone = {b: key for key, chain in self.legs.items() for b in chain}
        self._antenna_bones = {b for chain in self.antennae.values() for b in chain}

    # --- the legs ---
    def leg_of(self, role):
        """The key of the leg a bone (role name) belongs to, or None."""
        return self._leg_by_bone.get(role)

    def side(self, key):
        return key[0]

    def pair(self, key):
        """A leg's pair, counted from the front (1 is the front pair)."""
        return int(key[1:])

    def pairs(self):
        return sorted({self.pair(k) for k in self.legs})

    def antenna_bones(self):
        return self._antenna_bones

    # --- renaming ---
    def model_to_roles(self, bones):
        """A model's bone list (as in a geo file) with every bone and parent renamed to its role."""
        out = []
        for b in bones:
            b = dict(b)
            b['name'] = self.to_role.get(b['name'], b['name'])
            if b.get('parent'):
                b['parent'] = self.to_role.get(b['parent'], b['parent'])
            out.append(b)
        return out

    def clip_to_roles(self, clip):
        return _rename_clip(clip, self.to_role)

    def clip_to_bones(self, clip):
        return _rename_clip(clip, self.to_bone)

    def animations_to_bones(self, data):
        """A whole animation file's contents ({'animations': {name: clip}}) with its clips' bones renamed to bones."""
        out = dict(data)
        out['animations'] = {name: self.clip_to_bones(clip) for name, clip in data['animations'].items()}
        return out


def _rename_clip(clip, table):
    if 'bones' not in clip:
        return clip
    out = dict(clip)
    out['bones'] = {table.get(b, b): v for b, v in clip['bones'].items()}
    return out


_CACHE = {}


def plan_path(model):
    return os.path.join(assets(model), 'body_plans', f'{model}.json')


def load(model):
    """The body plan of a model (by its geo file's name), or None if it has none."""
    if model not in _CACHE:
        try:
            path = plan_path(model)
        except FileNotFoundError:
            path = ''   # no mod holds this model at all
        _CACHE[model] = Plan(json.load(open(path, encoding='utf-8'))) if os.path.exists(path) else None
    return _CACHE[model]


def geo_bones(model):
    geo = json.load(open(os.path.join(assets(model), 'geo', 'entity', f'{model}.geo.json'), encoding='utf-8'))
    return geo['minecraft:geometry'][0]['bones']


# --- checking ---------------------------------------------------------------------------------------------------------
def checks_problems(plan, bones):
    """What is wrong with the names in a plan's "checks" (review R12-14: a misspelt bone or clip pattern did not fail,
    it switched its check off for good: a knee check against no boxes, a jaw read as 0 degrees for ever). Bones are
    the model's own names (or roles); clip patterns must match a clip of the animation file the checks read."""
    import fnmatch
    ck = plan.data.get('checks') or {}
    if not ck and not plan.data.get('postures') and not plan.data.get('gaits'):
        return []
    out = []
    names = {b['name'] for b in bones} | set(plan.to_bone)
    stem = ck.get('animations', plan.data['model'])
    path = os.path.join(assets(stem), 'animations', 'entity', f'{stem}.animation.json')
    clips = set(json.load(open(path, encoding='utf-8'))['animations']) if os.path.exists(path) else None

    def bone(key, name):
        if name is not None and name not in names:
            out.append(f'checks.{key} names bone "{name}", the model has no such bone (its check would be switched off)')

    def clip(key, pattern):
        if clips is not None and not any(fnmatch.fnmatch(c, pattern) for c in clips):
            out.append(f'{key if key.split(".")[0] in ("postures", "gaits") else "checks." + key} names clip "{pattern}", '
                       'no clip matches it (its check would be switched off)')

    for key in ('body_bones', 'skip_bones', 'hide_in', 'hidden_at_rest'):
        for name in ck.get(key, []):
            bone(key, name)
    for part in ck.get('feet_parts', []):
        if not any(part in n for n in names):
            out.append(f'checks.feet_parts names "{part}", no bone of the model has it in its name')
    for name in (ck.get('hinge') or {}).get('bones', []):
        bone('hinge.bones', name)
    for key, fields in (('jaw', ('bone',)), ('carry', ('bone', 'jaw')), ('tail_drag', ('from', 'root'))):
        for field in fields:
            bone(f'{key}.{field}', (ck.get(key) or {}).get(field))
    for key in ('reach', 'surface_marks'):
        for row in ck.get(key, []):
            bone(key, row.get('bone'))
            if 'clip' in row:
                clip(key, row['clip'])
    for key in ('feet_free', 'tuck_ok', 'water', 'dig', 'wave', 'walk_clips', 'feet_up_ok', 'flight', 'on_ground', 'walks',
                'working_feet'):
        for pattern in ck.get(key, []):      # (a list of patterns, or a table keyed by them)
            clip(key, pattern)
    for pair in ck.get('switches', []):
        for pattern in pair[:2]:
            clip('switches', pattern)
    for name, posture in (plan.data.get('postures') or {}).items():
        if not isinstance(posture, dict):
            continue                                    # ("about")
        if 'hold' not in posture:
            out.append(f'postures.{name} has no "hold" (the clip it rests in: the game would not start)')
        for key in ('hold', 'down'):
            if key in posture:
                clip(f'postures.{name}.{key}', posture[key])
        for key in ('up', 'clips'):
            for c in posture.get(key, []):
                clip(f'postures.{name}.{key}', c)
    for name, gait in (plan.data.get('gaits') or {}).items():
        young = gait.get('young') if isinstance(gait, dict) else None
        if young:
            # a gait's young clip (the Motion Studio, the new phase 2, step 6): the game plays it under its size, at its
            # own speed from checks.walks (Gaits.read fails without one)
            clip(f'gaits.{name}.young', young.get('clip', ''))
            if young.get('clip') not in ck.get('walks', {}):
                out.append(f'gaits.{name}.young names clip "{young.get("clip")}" with no speed in checks.walks (the game would not start)')
            if not 0 < young.get('below', 0) <= 1:
                out.append(f'gaits.{name}.young.below should be a size between 0 and 1 (the young play it under it)')
    turns = plan.data.get('turns') or {}
    if turns:
        # turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28; framework Turns): each
        # names a gait of the plan, an angle, and its clips each way, each with the share of the stride it starts at;
        # a clip with no arc note gives the game no heading (Clips.arc)
        anims = json.load(open(path, encoding='utf-8'))['animations'] if os.path.exists(path) else None
        if not isinstance(turns.get('from'), (int, float)):
            out.append('turns has no "from" (the degrees a turn is a move from: the game would not read the plan)')
        bow = turns.get('bow')
        if bow is not None:
            # how the turn clips bow the body round their curve (step 5 part 3, 2026-11-28; framework Turns.Bow): each
            # piece of the chain the clips bow and how far along the curve it looks; the game bows the same pieces on
            # a steered walk, those no leg hangs from (it reads the chain and forebody to find each piece's parent)
            chain = plan.data.get('chain') or []
            for role, look in bow.items():
                if role == 'about':
                    continue
                if not isinstance(look, (int, float)):
                    out.append(f'turns.bow.{role} should be a number (px of the way along the curve)')
                if role not in chain:
                    out.append(f"turns.bow.{role} is not a piece of the plan's chain (the game would never bow it)")
            if not plan.data.get('forebody') or plan.data.get('forebody') not in chain:
                out.append("turns.bow needs the plan's \"forebody\" in its \"chain\" (each piece's parent is read from them)")
        for name, gait in turns.items():
            if not isinstance(gait, dict) or name == 'bow':
                continue                                # ("about", "from", "bow")
            if name not in (plan.data.get('gaits') or {}):
                out.append(f'turns.{name} is not a gait of the plan (its turns would never be played)')
            if not isinstance(gait.get('angle'), (int, float)):
                out.append(f'turns.{name} has no "angle" (the game would not read the plan)')
            for side in ('left', 'right'):
                entries = gait.get(side) or {}
                if not entries:
                    out.append(f'turns.{name}.{side} names no clip (the game would not read the plan)')
                for c, phase in entries.items():
                    clip(f'turns.{name}.{side}', c)
                    if not isinstance(phase, (int, float)) or not 0 <= phase < 1:
                        out.append(f'turns.{name}.{side}.{c}: its start should be a share of the stride, 0 up to 1')
                    notes = ((anims or {}).get(c) or {}).get('timeline') or {}
                    if anims is not None and c in anims and not any(str(v).startswith('arc ') for v in notes.values()):
                        out.append(f'turns.{name}.{side} names clip "{c}" with no arc note (the game would hand no heading)')
    duets = plan.data.get('duets') or {}
    if duets:
        anims = json.load(open(path, encoding='utf-8'))['animations'] if os.path.exists(path) else None
        for dname, dspec in duets.items():
            if not isinstance(dspec, dict):
                continue
            p_name = dspec.get('partner')
            if not p_name:
                out.append(f'duets.{dname} has no "partner"')
                continue
            p_plan = load(p_name)
            if p_plan is None:
                out.append(f'duets.{dname} names unknown partner plan "{p_name}"')
                continue
            p_ck = p_plan.data.get('checks') or {}
            p_stem = p_ck.get('animations', p_plan.data['model'])
            p_anim_path = os.path.join(assets(p_stem), 'animations', 'entity', f'{p_stem}.animation.json')
            p_anims = json.load(open(p_anim_path, encoding='utf-8'))['animations'] if os.path.exists(p_anim_path) else None
            ca, cb = dspec.get('clip_a'), dspec.get('clip_b')
            if not ca:
                out.append(f'duets.{dname} has no "clip_a"')
            elif anims is not None and ca not in anims:
                out.append(f'duets.{dname}.clip_a names missing clip "{ca}"')
            elif anims is not None and not any(str(v).startswith('stage ') for v in (anims[ca].get('timeline') or {}).values()):
                out.append(f'duets.{dname}.clip_a "{ca}" has no "stage <root> ..." timeline note')
            if not cb:
                out.append(f'duets.{dname} has no "clip_b"')
            elif p_anims is not None and cb not in p_anims:
                out.append(f'duets.{dname}.clip_b names missing clip "{cb}" on partner "{p_name}"')
            elif p_anims is not None and not any(str(v).startswith('stage ') for v in (p_anims[cb].get('timeline') or {}).values()):
                out.append(f'duets.{dname}.clip_b "{cb}" has no "stage <root> ..." timeline note')
            if anims is not None and p_anims is not None and ca in anims and cb in p_anims:
                la = float(anims[ca].get('animation_length', 0.0))
                lb = float(p_anims[cb].get('animation_length', 0.0))
                if abs(la - lb) > 0.005:
                    out.append(f'duets.{dname}: clip lengths differ ({ca}={la}s vs {cb}={lb}s)')
            for ek in ('entry_clip', 'exit_clip'):
                ec = dspec.get(ek)
                if ec:
                    if anims is not None and ec not in anims:
                        out.append(f'duets.{dname}.{ek} names missing clip "{ec}"')
                    if p_anims is not None and ec not in p_anims:
                        out.append(f'duets.{dname}.{ek} names missing clip "{ec}" on partner "{p_name}"')
            for sb in dspec.get('soft_bones', []):
                if sb not in names and sb not in p_plan.to_bone:
                    out.append(f'duets.{dname}.soft_bones names unknown bone "{sb}"')
            p_names = set(p_plan.to_bone) | set(p_plan.to_bone.values())
            for beat in dspec.get('beats', []):
                if not isinstance(beat, dict) or 't' not in beat or 'name' not in beat:
                    out.append(f'duets.{dname}.beats entry must have "t" and "name"')
                    continue
                if beat.get('kind') == 'contact':
                    if beat.get('bone_a') not in names:
                        out.append(f'duets.{dname}.beats.{beat["name"]} names unknown bone_a "{beat.get("bone_a")}"')
                    if beat.get('bone_b') not in p_names:
                        out.append(f'duets.{dname}.beats.{beat["name"]} names unknown bone_b "{beat.get("bone_b")}" on "{p_name}"')
    if plan.data.get('postures') and 'standing' not in plan.data['postures']:
        out.append('postures has no "standing" (every way starts and ends there; the game would not read the plan)')
    return out


def posture_switches(data, loops=None):
    """The clip changes a plan's clip map makes in the game (the Motion Studio, the new phase 2, step 5, 2026-11-27;
    the framework's ClipMap walks them): for each posture, standing's hold into its way down; the way down played out
    straight into each of its clips (no calm tick), and turned back by its way up; each clip of it into its first way
    up (any of them is cut by getting up), and its hold into the other ways up (a goal's pick, as a wake-up's stretch);
    each way up into standing's hold; its hold into each of its own clips and each back to its hold (a one-shot's end).
    With loops (the animal's clips: name -> whether it loops), also what the map's walk makes from any standing loop
    (a walk, a stalk, a mood: ClipMap.way goes down from whatever stands; review 2026-11-27) into each way down, and
    from each way up into each standing loop and each other posture's way down (a played-out way up hands over to the
    clip wanted). A standing one-shot played out goes the same ways from its last pose: not listed (its end is near
    idle's pose, and listing every one would treble the checks). clip_check.py --switches checks these with the plan's
    own list."""
    postures = data.get('postures') or {}
    stand = (postures.get('standing') or {}).get('hold', 'idle')
    out = []

    def add(a, b):
        if a != b and [a, b] not in out:
            out.append([a, b])

    for name, p in postures.items():
        if name == 'standing' or not isinstance(p, dict):
            continue
        hold, down, ups, clips = p['hold'], p.get('down'), p.get('up', []), p.get('clips', [])
        inside = [hold] + clips
        if down:
            add(stand, down)
            for c in inside:
                add(down, c)
            if ups:
                add(down, ups[0])
        for c in inside:
            if ups:
                add(c, ups[0])
        for u in ups[1:]:
            add(hold, u)
        for u in ups:
            add(u, stand)
        for c in clips:
            add(hold, c)
            add(c, hold)
    if loops:
        named = {c for p in postures.values() if isinstance(p, dict)
                 for c in [p.get('hold'), p.get('down')] + p.get('up', []) + p.get('clips', []) if c}
        # (a face_<mood> clip plays on the face's own layer over the body's, never in its place)
        standing = [c for c, loop in loops.items() if loop and c not in named and not c.startswith('face_')]
        downs = {n: p.get('down') for n, p in postures.items() if isinstance(p, dict) and n != 'standing' and p.get('down')}
        for c in standing:
            for d in downs.values():
                add(c, d)
        for n, p in postures.items():
            if n == 'standing' or not isinstance(p, dict):
                continue
            for u in p.get('up', []):
                for c in standing:
                    add(u, c)
                for m, d in downs.items():
                    if m != n:
                        add(u, d)
    return out


def game_read_problems(plan):
    """What in a plan the game cannot read as it loads (2026-11-30: Neon's python wrote its gaits as a "speed" each and
    the chicks' plans had no bones table; both passed this check and made the whole mod fail to load). Mirrors what
    framework BodyPlans.read and Gaits.read take from every plan listed in an index.json: sentences, empty when fine."""
    def number(v):
        return isinstance(v, (int, float)) and not isinstance(v, bool)

    out = []
    data = plan.data
    if not isinstance(data.get('bones'), dict):
        out.append('no "bones" table (role -> the model\'s bone): the game reads it for every listed plan '
                   'and would not load')
    gaits = data.get('gaits')
    if gaits is None:
        return out
    say = ' (the game\'s gait reader, framework Gaits.read, would fail and the mod would not load)'
    if not isinstance(gaits, dict) or not isinstance(gaits.get('order'), list):
        return out + ['gaits has no "order" list of its gaits, slowest first' + say]
    walks = (data.get('checks') or {}).get('walks')
    if not isinstance(walks, dict):
        return out + ['gaits need checks.walks, each gait clip\'s own speed (model px a second at size 1)' + say]
    names = list(gaits['order']) + [k for k in gaits if k not in ('order', 'about') and k not in gaits['order']]
    for name in names:
        g = gaits.get(name)
        if not isinstance(g, dict):
            out.append(f'gaits.{name} is not a table of its numbers' + say)
            continue
        if name not in walks:
            out.append(f'gait "{name}" has no clip speed in checks.walks' + say)
        young = g.get('young')
        for key in ('min', 'max'):
            if not number(g.get(key)):                  # the grown gait's own, read even when it has a young clip
                out.append(f'gaits.{name} has no number "{key}" (its clip\'s play-speed limit)' + say)
        if 'from' in g and not number(g['from']):
            out.append(f'gaits.{name}.from is not a number' + say)
        for part, table in (('', g), ('.young', young if isinstance(young, dict) else {})):
            change = table.get('change')
            if change is not None and not (isinstance(change, dict) and all(number(v) for v in change.values())):
                out.append(f'gaits.{name}{part}.change is not a table of seconds by gait' + say)
        if young is not None:
            if not isinstance(young, dict) or 'clip' not in young or not number(young.get('below')):
                out.append(f'gaits.{name}.young needs its "clip" and the size it is played "below"' + say)
            elif young['clip'] not in walks:
                out.append(f'young clip "{young["clip"]}" of gait "{name}" has no clip speed in checks.walks' + say)
    return out


def problems(plan, bones):
    """What is wrong between a plan and its model's bones (a list of sentences; empty when all is well)."""
    out = []
    names = {b['name'] for b in bones}
    for role, bone in plan.to_bone.items():
        if bone not in names:
            out.append(f'the plan names bone "{bone}" (role {role}), the model has no such bone')
    for name in sorted(names - set(plan.to_bone.values())):
        out.append(f'the model\'s bone "{name}" is not in the plan\'s bones table')
    used = [plan.root, plan.forebody, plan.head] + plan.jaws + sorted(plan.antenna_bones()) + list(plan.sockets.values())
    used += plan.head_player + [j for p in plan.spine for j, _ in p['joints']] + [b for chain in plan.legs.values() for b in chain]
    used += [b for chain in plan.wings.values() for b in chain]
    for role in used:
        if role not in plan.to_bone:
            out.append(f'role "{role}" is used in the plan but missing from its bones table')
    for key, chain in plan.wings.items():
        if not re.match(r'[lr]\d*$', key):
            out.append(f'wing key "{key}" should be l or r (or l1/r1)')
        if len(chain) < 2:
            out.append(f'wing {key} has {len(chain)} bone(s); expected at least 2 (inner to outer)')
        other = ('r' if key[0] == 'l' else 'l') + key[1:]
        if other not in plan.wings:
            out.append(f'wing {key} has no partner {other} on the other side')
    for key, chain in plan.legs.items():
        if not re.match(r'[lr]\d+$', key):
            out.append(f'leg key "{key}" should be l or r and a pair number (l1 is the front left leg)')
        allowed = (2, 3, 4) if 'family' in plan.data else (3,)  # 2 (Neon, the honey bee's two-bone legs)
        if len(chain) not in allowed:
            out.append(f'leg {key} has {len(chain)} bones; expected {" or ".join(map(str, allowed))}')
    for key in plan.legs:
        other = ('r' if key[0] == 'l' else 'l') + key[1:]
        if other not in plan.legs:
            out.append(f'leg {key} has no partner {other} on the other side (a lost leg is the gait maker\'s job, not the plan\'s)')
    for role in plan.data.get('chain', []):
        if role not in plan.to_bone:
            out.append(f'role "{role}" is in the chain but missing from its bones table')
    parents = {b['name']: b.get('parent') for b in bones}
    for i, piece in enumerate(plan.spine):
        if abs(sum(s for _, s in piece['joints']) - 1.0) > 1e-6:
            out.append(f'spine piece {i}: its joints\' shares add up to {sum(s for _, s in piece["joints"]):g}, not 1')
        for key in ('max_pitch', 'max_yaw'):
            if key not in piece:
                out.append(f'spine piece {i} has no {key} (a real joint\'s reach, written by hand)')
        if i > 0:
            # each piece hangs off the one in front (its first joint's bone a child of that piece's last), so the
            # bends add up along the spine as the segments do in a real body
            first = plan.to_bone.get(piece['joints'][0][0])
            behind = plan.to_bone.get(plan.spine[i - 1]['joints'][-1][0])
            if first in parents and parents[first] != behind:
                out.append(f'spine piece {i}: bone "{first}" should hang off "{behind}" (the piece in front)')
    return out


def stale(plan):
    """The plan's measured numbers that no longer match its model (a model changed since `measure`): sentences."""
    out = []
    if 'family' in plan.data:
        return out                              # an animal's plan: no climb or spine numbers (only insects have them)
    numbers = measured(plan.model)
    for key, value in numbers.items():
        if key in plan.approved or key in plan.hand_set:
            continue
        written = get_number(plan.data, key)
        if written is None or abs(written - value) > 0.005:
            out.append(f'{key} is {written}, the model gives {value}: run python tools/body_plan.py measure {plan.model}')
    return out


# --- measuring the climbing numbers -----------------------------------------------------------------------------------
# The tightest curve the path takes, as a share of the body's length (front end to rear end): the approved worker's
# 3.0 units over its 11.1 (2026-10-16), so every body turns as tightly for its size (my pick, to confirm).
TIGHTEST_SHARE = 0.27


def measured(model):
    """The climb and spine numbers worked out from the model (model units, 2 decimals), by key ("climb.front_feet",
    "spine.0.from", ...): the feet from the walk's average stance (the rest pose if it has no walk), the ends from the
    body without its legs and antennae, each spine piece from its bones' boxes at rest."""
    sys.path.insert(0, HERE)
    import anim_lab as lab
    m = lab.Model(model)
    plan = m.plan
    walk = lab.load_clips(model, m).get('walk') if os.path.exists(
        os.path.join(assets(model), 'animations', 'entity', f'{model}.animation.json')) else None
    poses = [walk.pose(walk.length * i / 40) for i in range(40)] if walk else [{}]
    pairs = plan.pairs()
    front_keys = [k for k in plan.legs if plan.pair(k) == pairs[0]]
    hind_keys = [k for k in plan.legs if plan.pair(k) == pairs[-1]]
    tips = [m.foot_tips(p) for p in poses]
    front_feet = sum(-t[k][2] for t in tips for k in front_keys) / (len(tips) * len(front_keys))
    hind_feet = sum(t[k][2] for t in tips for k in hind_keys) / (len(tips) * len(hind_keys))
    own = {}
    for bone, corners, _ in m.posed({}):
        if plan.leg_of(bone) is not None or bone in plan.antenna_bones():
            continue
        zs = [p[2] for p in corners]
        lo, hi = own.get(bone, (math.inf, -math.inf))
        own[bone] = (min(lo, min(zs)), max(hi, max(zs)))
    front_end = -min(lo for lo, _ in own.values())
    rear_end = max(hi for _, hi in own.values())
    out = {'climb.front_feet': front_feet, 'climb.hind_feet': hind_feet, 'climb.front_end': front_end,
           'climb.rear_end': rear_end, 'climb.tightest_curve': TIGHTEST_SHARE * (front_end + rear_end)}
    children = {}
    for b in m.bones:
        children.setdefault(b.get('parent'), []).append(b['name'])
    later = set()

    def extent(bone):
        """A bone's boxes with everything hanging off it, but not the spine's later pieces (they lie farther back)."""
        lo, hi = own.get(bone, (math.inf, -math.inf))
        for child in children.get(bone, []):
            if child not in later:
                clo, chi = extent(child)
                lo, hi = min(lo, clo), max(hi, chi)
        return lo, hi

    for i, piece in enumerate(plan.spine):
        later = {j for p in plan.spine[i + 1:] for j, _ in p['joints']}
        first, last = piece['joints'][0][0], piece['joints'][-1][0]
        out[f'spine.{i}.hinge'] = extent(first)[0]
        out[f'spine.{i}.from'], out[f'spine.{i}.to'] = extent(last)
    return {k: round(v, 2) for k, v in out.items()}


def get_number(data, key):
    part, *rest = key.split('.')
    if part == 'climb':
        return data.get('climb', {}).get(rest[0])
    pieces = data.get('spine', [])
    i = int(rest[0])
    return pieces[i].get(rest[1]) if i < len(pieces) else None


def set_number(data, key, value):
    part, *rest = key.split('.')
    if part == 'climb':
        data.setdefault('climb', {})[rest[0]] = value
    else:
        data['spine'][int(rest[0])][rest[1]] = value


def measure(model):
    """Writes the model's measured climb and spine numbers into its plan, keeping the approved ones (and saying what
    measuring would give for them)."""
    plan = load(model)
    data = json.loads(json.dumps(plan.data))
    if 'spine' not in data and data.get('waist'):
        data['spine'] = [{'joints': data.pop('waist')}]
    data.pop('waist', None)
    lines = []
    for key, value in measured(model).items():
        if key in plan.approved:
            lines.append(f'  {key}: kept {get_number(data, key)} (approved; measuring gives {value})')
        elif key in plan.hand_set:
            lines.append(f'  {key}: kept {get_number(data, key)} (set by hand; measuring gives {value})')
        else:
            old = get_number(data, key)
            set_number(data, key, value)
            if old != value:
                lines.append(f'  {key}: {old} -> {value}')
    write_plan(model, data)
    _CACHE.pop(model, None)
    print(f'{model}: ' + ('measured' if lines else 'unchanged'))
    for line in lines:
        print(line)


def soft_problems(plan, bones):
    """What is wrong with a plan's soft joints: a bone that is not there or hangs from nothing, a joint turned in the model at
    rest (the rule in tools/soft_joints.py takes the boxes as they lie, unturned), or a leg hanging inside the blend."""
    out, by_name = [], {b['name']: b for b in bones}
    for role, length in (plan.data.get('soft') or {}).items():
        name = plan.to_bone.get(role, role)
        bone = by_name.get(name)
        if bone is None or not bone.get('parent'):
            out.append(f'soft names "{role}", ' + ('the model has no such bone' if bone is None else 'which hangs from no bone'))
            continue
        if not bone.get('cubes') or not length > 0:
            out.append(f'soft "{role}" needs boxes on the bone and a length over 0')
        if any(abs(v) > 1e-6 for v in bone.get('rotation') or []):
            out.append(f'soft "{role}" is turned in the model at rest: the soft rule does not know that yet')
        for other in bones:
            if other is not bone and other.get('parent') in (name, bone['parent']):
                d = abs(other['pivot'][2] - bone['pivot'][2])
                if d < length:
                    out.append(f'soft "{role}": {other["name"]} hangs {d:.2f} px from it, inside its blend of {length} (it would come loose)')
    return out


def check_all():
    listed = all_plans()
    bad = 0
    for model, mod in listed:
        plan = load(model)
        if plan is None or mod_paths.model_mod(model) != mod:
            print(f'{model}: listed in the index.json of {mod} but has no plan file there')
            bad += 1
            continue
        found = game_read_problems(plan)
        found += problems(plan, geo_bones(model))
        found += checks_problems(plan, geo_bones(model))
        found += soft_problems(plan, geo_bones(model))
        found += [] if found else stale(plan)
        print(f'{model}: ' + ('OK' if not found else f'{len(found)} problem(s)'))
        for p in found:
            print('  ' + p)
        bad += len(found)
    for mod in plan_mods():
        on_disk = {f[:-5] for f in os.listdir(plans_folder(mod)) if f.endswith('.json') and f != 'index.json'}
        for model in sorted(on_disk - {m for m, md in listed if md == mod}):
            print(f'{model}: a plan file not listed in the index.json of {mod} (the game would not read it)')
            bad += 1
    return bad


# --- a starter plan ---------------------------------------------------------------------------------------------------
def starter(model):
    """A plan for a model whose bones follow the placeholder names (leg_l1, leg_l1_lower, leg_l1_foot, antenna_l_1,
    mandible_l, carry, petiole, ...): the roles are the bone names as they are."""
    bones = geo_bones(model)
    names = [b['name'] for b in bones]
    legs = {}
    for n in names:
        m = re.match(r'leg_([lr])(\d+)$', n)
        if m:
            key = m.group(1) + m.group(2)
            legs[key] = [n, f'{n}_lower', f'{n}_foot']
    legs = dict(sorted(legs.items(), key=lambda kv: (int(kv[0][1:]), kv[0][0])))
    antennae = {}
    for side in ('l', 'r'):
        chain = sorted(n for n in names if re.match(fr'antenna_{side}_\d+$', n))
        if chain:
            antennae[side] = chain
    jaws = [n for n in names if n.startswith('mandible')]
    sockets = {n: n for n in names if n == 'carry'}
    head_player = [n for n in names if n.startswith(('head', 'mandible', 'antenna', 'carry'))]
    waist = [n for n in ('petiole', 'postpetiole', 'abdomen') if n in names]
    segments = ['abdomen'] + sorted((n for n in names if re.match(r'abdomen_\d+$', n)), key=lambda n: int(n.split('_')[1]))
    segments = segments if 'abdomen' in names else []
    shares = {'petiole': 0.40, 'postpetiole': 0.35, 'abdomen': 0.25} if len(waist) == 3 else {w: 1.0 / len(waist) for w in waist}
    return {
        'about': 'Body plan (tools/body_plan.py explains every part). "bones" is the rename table: role name (left, '
                 'used everywhere else in this file and in the tools) to the bone name in the model (right). The names '
                 'are the placeholder models\' for now; when the real model has other bone names, change only the '
                 'right-hand side, then run python tools/body_plan.py check.',
        'model': model,
        'bones': {n: n for n in names},
        'root': 'body',
        'forebody': 'forebody',
        'legs': legs,
        'head': {'bone': 'head', 'jaws': jaws, 'antennae': antennae, 'sockets': sockets},
        'head_player': head_player,
        # one piece (an ant's waist and gaster, or a one-piece abdomen), or one piece per segment of a soft abdomen
        # (abdomen, abdomen_2, ...); its reach my picks, to confirm, and its places worked out by `measure`
        'spine': ([{'joints': [{'bone': n, 'share': 1.0}], 'max_pitch': 15, 'max_yaw': 6} for n in segments]
                  if len(segments) > 1 else
                  [{'joints': [{'bone': w, 'share': shares[w]} for w in waist], 'max_pitch': 60, 'max_yaw': 25}] if waist else []),
    }


def plan_text(data):
    text = json.dumps(data, indent=1)
    # Short lists on one line, so a leg reads as one line of the file.
    text = re.sub(r'\[\s*((?:"[^"]*",\s*)*"[^"]*")\s*\]', lambda m: '[' + re.sub(r',\s*', ', ', m.group(1)) + ']', text)
    text = re.sub(r'\{\s*("bone": "[^"]*"),\s*("share": [0-9.]+)\s*\}', r'{\1, \2}', text)
    return text + '\n'


# Sections a model maker writes only part of: what the maker leaves out of them is kept too, one level down, and so
# are the entries others added to the maker's own lists and tables there (a clip's speed in checks.walks, a held clip
# in checks.feet_free; review 2026-11-27: only "switches" was joined, so a maker run dropped the rest).
MIXED = ('checks', 'verify')
JOINED = ('switches',)        # (kept for a maker on another branch that names it; every list in MIXED is joined now)


def keep_sections(path, data, say=True):
    """The plan to write over the file at path, keeping everything of that file the maker's plan lacks (the Motion
    Studio, the new phase 2, ideas 56 and 58, 2026-11-27; it grew from keep_gaits, 2026-11-25).

    A model maker writes what it knows of an animal (its bones, legs, chain, its own checks and clip changes). Other
    tools and Claude add the rest to the same file: the gait table (clip_check.py --gait-changes --write), the spots,
    holds and strikes (tools/spots.py reads them), checks.controller and checks.drawn_ahead (read from the Java), the
    course, the verify films, clip changes the game makes. The game cannot do without some of them, and rerunning a
    maker wiped them (lion_models.py game, buffalo_models.py game). The rule, for every maker alike: the maker's sections
    and values win; a section of the file the maker does not write is kept where it stood; inside "checks" and
    "verify" a key the maker does not write is kept, and so is each entry of a list (after the maker's own) or table
    there that the maker's lacks (a clip's speed added to checks.walks, a held clip to checks.feet_free). With say, prints what was kept (a key the maker dropped on purpose shows there: delete it by hand)."""
    if not os.path.exists(path):
        return data
    try:
        with open(path, encoding='utf-8') as f:
            old = json.load(f)
    except ValueError:
        return data
    if not isinstance(old, dict) or not isinstance(data, dict):
        return data
    kept = []

    def merge(was, new, where, depth):
        out = []
        for k, v in new.items():
            if k in was and depth == 0 and k in MIXED and isinstance(v, dict) and isinstance(was[k], dict):
                v = merge(was[k], v, where + [k], depth + 1)
            elif k in was and (depth == 1 or k in JOINED) and isinstance(v, list) and isinstance(was[k], list):
                extra = [e for e in was[k] if e not in v]
                if extra:
                    kept.append(f"{'.'.join(where + [k])} (+{len(extra)})")
                    v = v + extra
            elif k in was and depth == 1 and isinstance(v, dict) and isinstance(was[k], dict):
                extra = {kk: vv for kk, vv in was[k].items() if kk not in v}
                if extra:
                    kept.append(f"{'.'.join(where + [k])} (+{len(extra)})")
                    v = {**v, **extra}
            out.append((k, v))
        names = list(was)
        for i, k in enumerate(names):
            if k in new:
                continue
            kept.append('.'.join(where + [k]))
            before = next((names[j] for j in range(i - 1, -1, -1) if any(n == names[j] for n, _ in out)), None)
            at = 0 if before is None else next(j for j, (n, _) in enumerate(out) if n == before) + 1
            out.insert(at, (k, was[k]))
        return dict(out)

    merged = merge(old, data, [], 0)
    if say and kept:
        print(f'  {os.path.basename(path)}: kept from the plan on disk: ' + ', '.join(kept))
    return merged


keep_gaits = keep_sections        # (its old name, for a maker on another branch that still calls it)


def write_plan(model, data):
    os.makedirs(os.path.dirname(plan_path(model)), exist_ok=True)
    data = keep_sections(plan_path(model), data)
    with open(plan_path(model), 'w', encoding='utf-8', newline='\n') as f:
        f.write(plan_text(data))


def rewrite_plan(model, change):
    """Changes a plan in place (change(data) edits the plan as read) in the style its file is written in: this tool's
    own (short lists on one line) or plain JSON (the model makers' plans), so a diff shows only the change."""
    path = plan_path(model)
    old = open(path, encoding='utf-8').read().replace('\r\n', '\n')
    data = json.loads(old)
    ours = plan_text(data) == old
    change(data)
    text = plan_text(data) if ours else json.dumps(data, indent=1, ensure_ascii=False) + ('\n' if old.endswith('\n') else '')
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    return data


# --- the rename test --------------------------------------------------------------------------------------------------
def rename_test(model='worker_ant'):
    """Proves a model with other bone names works the same (what happens when the user's Blockbench model arrives): every
    bone is given a made-up new name in the model, its clips and its plan's rename table; the lab then reads the renamed
    model and clips and must find exactly the same feet, the same checks and the same walk."""
    sys.path.insert(0, HERE)
    import anim_lab as lab
    import ant_motion as mo
    plan = load(model)
    data = json.loads(json.dumps(plan.data))
    data['bones'] = {role: 'Renamed' + ''.join(w.title() for w in bone.split('_')) for role, bone in plan.to_bone.items()}
    renamed = Plan(data)
    geo = [dict(b, name=renamed.to_bone[plan.to_role[b['name']]],
                **({'parent': renamed.to_bone[plan.to_role[b['parent']]]} if b.get('parent') else {}))
           for b in geo_bones(model)]
    assert not problems(renamed, geo), problems(renamed, geo)
    a = lab.Model(model)
    b = lab.Model(model, bones=renamed.model_to_roles(geo))
    assert a.feet == b.feet and [c[:2] for c in a.cubes] == [c[:2] for c in b.cubes], 'the renamed model reads differently'
    anims = json.load(open(os.path.join(assets(model), 'animations', 'entity', f'{model}.animation.json'), encoding='utf-8'))
    file_b = renamed.animations_to_bones({'animations': {n: plan.clip_to_roles(c) for n, c in anims['animations'].items()}})
    assert all(not set(c.get('bones', {})) & set(plan.to_bone.values()) for c in file_b['animations'].values()), \
        'a clip kept an old bone name'
    for name, clip in anims['animations'].items():
        ca = lab.Clip(name, plan.clip_to_roles(clip))
        cb = lab.Clip(name, renamed.clip_to_roles(file_b['animations'][name]))
        assert lab.check(a, ca, quiet=True) == lab.check(b, cb, quiet=True), f'{name}: the checks differ'
    wa = mo.walk(mo.Rig(a), 0.5, keys=20)[0].bones()
    wb = mo.walk(mo.Rig(b), 0.5, keys=20)[0].bones()
    assert wa == wb, 'the walk made on the renamed model differs'
    print(f'rename test: {model} with every bone renamed reads, checks and walks exactly the same '
          f'({len(anims["animations"])} clips)')


# --- the box budget (docs/plans/model-workshop.md, step 2, 2026-11-19) --------------------------------------------------
# Boxes cost drawing time for every one on screen, so what a model may spend depends on how many are seen at once and
# how big it is in the game (a geo file does not say: insects are drawn scaled down). My picks: a colony insect may
# be up to about 60 on screen, so it stays lean (the Matabele's far look, 54 boxes, is what most of a raid column
# shows); small animals come in numbers; a big animal is one or two at a time and earns the most. Remains count as
# the animal they come from. A model over its budget is a warning to look at, not an error.
BOX_BUDGET = {'colony insect': 250, 'small animal': 150, 'medium animal': 250, 'large animal': 400}
BOX_KIND = [('worker_ant', 'colony insect'), ('termite_', 'colony insect'), ('matabele_', 'colony insect'),
            ('snail', 'small animal'), ('crab', 'small animal'), ('tilapia', 'small animal'),
            ('remains_tilapia', 'small animal'), ('catfish', 'medium animal'), ('remains_catfish', 'medium animal'),
            ('crocodile', 'large animal'), ('monitor', 'large animal'), ('hippo', 'large animal'),
            ('otter', 'medium animal'), ('bull_shark', 'large animal'),
            ('lion', 'large animal'), ('lioness', 'large animal'), ('lion_cub', 'medium animal'),
            ('buffalo', 'large animal'), ('martial_eagle', 'large animal'),
            ('african_rock_python', 'large animal')]


def box_kind(model):
    """The budget's kind for a model: the longest matching name start in BOX_KIND (None if it is not listed)."""
    hits = [(len(k), kind) for k, kind in BOX_KIND if model.startswith(k)]
    return max(hits)[1] if hits else None


def box_counts(model, mod):
    geo = json.load(open(os.path.join(mod_paths.assets(mod), 'geo', 'entity', f'{model}.geo.json'), encoding='utf-8'))
    bones = geo['minecraft:geometry'][0]['bones']
    cubes = [c for b in bones for c in b.get('cubes', [])]
    slanted = sum(1 for c in cubes if any(abs(r) > 1e-6 for r in c.get('rotation', (0, 0, 0))))
    return len(cubes), slanted, len(bones)


def boxes_report():
    """Prints every model's boxes against its budget; returns the models over it (or not listed)."""
    flagged = []
    print(f'{"model":28} {"kind":14} {"boxes":>5} {"budget":>6} {"slanted":>7} {"bones":>5}')
    for model, mod in mod_paths.models():
        n, slanted, bones = box_counts(model, mod)
        kind = box_kind(model)
        budget = BOX_BUDGET.get(kind)
        note = '' if budget and n <= budget else ('  OVER by %d' % (n - budget) if budget else '  not in the budget table')
        if note:
            flagged.append(model)
        print(f'{model:28} {kind or "?":14} {n:5} {budget or "-":>6} {slanted:7} {bones:5}{note}')
    print(f'\n{len(flagged)} to look at' + (': ' + ', '.join(flagged) if flagged else '') +
          ' (a warning only; budgets in BOX_BUDGET, tools/body_plan.py)')
    return flagged


if __name__ == '__main__':
    args = sys.argv[1:]
    if args[:1] == ['rename-test']:
        rename_test(*args[1:])
    elif args[:1] == ['new'] and len(args) == 2:
        write_plan(args[1], starter(args[1]))
        index = draft_index if mod_paths.is_draft(args[1]) else index_path
        print(f'wrote {plan_path(args[1])}; add "{args[1]}" to {index(mod_paths.model_mod(args[1]))}, '
              f'then run measure {args[1]}')
    elif args[:1] == ['measure'] and len(args) == 2:
        for name in [m for m, _ in all_plans()] if args[1] == 'all' else [args[1]]:
            measure(name)
    elif args[:1] == ['boxes']:
        boxes_report()
    elif args[:1] in (['check'], []):
        sys.exit(1 if check_all() else 0)
    else:
        print(__doc__)
