# Idle moments: the small things an animal does while you watch

The user, 23 December 2026, of the hyenas that sniff, sit and laugh by chance at night: "I love the idle thing they do ... its what makes
them feel alive rather than it having to trigger a cut scene to see". So: short, plain, everyday moments. Films first; no game code until
the user has seen them. The hyenas' own sniff, sit and laugh stay as they are.

**Every one of them** starts and ends in the animal's idle pose at 0.00 s, and may be broken off at any moment (no part turns more than half
way round, so the blend back to idle is short and never spins). Legs under the body; the whole body takes part; one idea each.

## The stories

| Clip | About | The story | What the real one does |
|---|---|---|---|
| `scratch_ear` | 4.7 s | An itch behind the left ear: the ear twitches, she drops onto her haunches, leans her head into her hind foot and kicks away at it in two bursts, her whole body rocking; a blissful stop with the foot still up; foot down, up again, ears flapped | Scratches as a dog does |
| `yawn_stretch` | 4.4 s | She slides her forelegs out, chest low and rump high, comes up through it into a huge yawn, head going up, and it snaps shut; a little shake | The long stretch and wide yawn on getting up |
| `roll_back` | 8.5 s | She smells something wonderful in the dust, goes down on it shoulder first, tips over onto her back, wriggles, lies there a moment with her paws folded in the air, quite happy; back over the same way, up, and shakes the dust out | Rolls in what smells good: shoulder first, then the whole back (Kruuk) |
| `greet_a`, `greet_b` | 7.6 s | The lower one comes up ears back, noses nearly touch, they stand side by side head to tail; it lifts its near hind leg first, she sniffs, then lifts hers; tails up; they part | The spotted hyena's own greeting: head to tail, near hind leg lifted, the lower one first (Kruuk; East and others 1993) |
| `pester_a`, `pester_b` | 8.8 s | The cub (b) bows and hops at a grown one that looks the other way; it gets up on her shoulder and has her ear; she shakes it off, lays her heavy chin on it, and it squirms out backwards, sits, and bounces at her again | Cubs play at patient grown ones, which let them |
| `gemsbok.flies` | 3.8 s | An ear flicks, the other; the tail slaps one flank, then the other; one fly will not go: a stamp, and the head thrown back at its side; it is gone | "wag their ears, shake their heads, swat their backs with their tails or with their heads in a licking motion" (Saiz 1975) |
| `gemsbok.shake` | 3.2 s | It sets its feet, and a shake runs from the nose to the tail: head and ears, neck, shoulders, barrel, rump, the tail last; stands, a little dazed | As a horse or a dog does |
| `gemsbok.scratch_horn` | 5.0 s | The skin twitches on its left flank; it looks AWAY, nose up and to the right, which lays the horns back along the left side, and it rubs the itch with a tip in slow strokes, eyes half shut; one last good one | Scratches itself with the horn's tip or its shaft (Saiz) |
| `gemsbok.nudge_a`, `nudge_b` | 7.2 s | One comes up beside the other and pushes its shoulder with its muzzle; nothing; it leans in harder and the other has to take a step; that one points its horns at it over its shoulder, once; then they stand side by side | They do not groom each other, and keep a horn's length: so it is a "move over", with the horn pointed back as the answer (Saiz; Walther) |
| `gemsbok.calf_play` | 3.0 s | There already (`claude/gemsbok-moves-7acd28`), used as it is | |

## Made (23 December 2026)

All ten, as films; three were shown early and liked ("so cute": `yawn_stretch`, `scratch_horn`, `calf_play`). Makers: `tools/spotted_hyena_idle.py`
(alone), `tools/spotted_hyena_meet.py` (the two hyena pairs), `tools/gemsbok_idle.py`, `tools/gemsbok_meet.py`, with `tools/idle_duets.py`
shared by the pairs; the animals' own makers call them. The pairs are duets (`duets/spotted_hyena.json`, `duets/gemsbok.json`).
From `claude/gemsbok-moves-7acd28`: the gemsbok's three models with two more joints in the trunk (no box moved), its body plans, block moves,
spots, 12 clips and maker. Not taken: that branch's pack hunt and its changes to `gemsbok.md`.

Nose to nose or side by side, the pairs start and end this far apart, middle to middle at size 1: greet 4.0 and 1.6 blocks, pester 2.1 and
1.6, nudge 2.8 and 1.5.

**Left as it is:** the checker still marks the lifted hind leg in `greet` (meant) and a few overlaps of a pixel or so on steps; the calf's
hooves shuffle half a pixel when it plays the grown one's `shake`; `scratch_horn` is measured on the bull, on the cow the tip is up to a pixel off.

## The cub's own (asked for by the user after the ten films: "more animations with the baby hyena")

Films first again. Played by the cub only (size 0.55); each starts and ends in the idle pose, the grown one of `cub_climb` in `rest`.

| Clip | About | The story | What the real one does |
|---|---|---|---|
| `cub_shy` | 5.6 s | A tuft of grass waves in the wind. The cub takes it for somebody: ears flat, it shrinks and bobs its head at it, very politely; nothing; it stretches its neck to sniff, starts back with a hop, then stands tall, rather proud | Cubs bob their heads in respect to guinea fowl "and even to plants waving in the wind" (Holekamp and Smale 1998) |
| `cub_doze` | 7.7 s | It sits down, its eyes close, the head sinks, jerks up; sinks again, the whole body leaning; it topples on its side, wakes, is up at once and looks about: nobody saw that | My pick: any very young animal |
| `cub_whoop` | 5.8 s | It wants to call like the big ones: nose to the ground, a deep breath, the head comes up and a tiny call lifts its forefeet off the ground; it looks round to see who that was; listens | The whoop starts with the head low; cubs that reach a kill whoop in excitement (Holekamp) |
| `cub_stick` | 6.6 s | With a stick in its mouth: it shakes it dead, hops with it, tosses it up, loses it, it lands on its nose; it stares at it, pounces, and has it again | Cubs wrestle with sticks and run about with them (MSU hyena project) |
| `cub_climb_a`, `cub_climb_b` | 9.6 s | A grown one (a) rests. The cub (b) scrambles up on her back and stands there, king of the hill; she looks round at it, sighs, and leans; it slides off over her side, lands on its bottom, and shakes itself | Cubs run and tumble right over resting grown ones, which do not flinch |
| `cub_tug_a`, `cub_tug_b` | 9.4 s | Two cubs. One (a) has a stick, the other (b) takes the other end; both pull, rumps low, this way and that; a lets go to get a better grip, b sits down hard with the stick in its mouth, looks at it, amazed, tosses it up, catches it across the middle and hops off; a sulks | Tug-of-war over sticks, bones and scraps of skin, the favourite game at the den |

The stick is in the mouth when a clip starts, and in a mouth when it ends, so the game can simply let a cub carry one, and a clip broken off
leaves it in the mouth. Its path is kept beside the clip (Neon's model is not touched).

**Made (24 December 2026); the user loves all six.** Makers: `tools/spotted_hyena_cub.py` (alone), `tools/spotted_hyena_cub_pairs.py`
(the pairs, duets like `pester`). The stick is 9 px long in `cub_stick` and 14 in `cub_tug`; its path is `stick_at` and `tug_boxes` there. A film draws
it, and the grass tuft, as a `Prop` (`tools/hunt_film.py`).

## The model mended (24 December 2026, the user: "look to the fur how it just cuts and the model cuts")

The mane was three stiff combs on three bones and its roots did not reach the back; the trunk was three boxes with a slope each. Bent, both tore apart.
Mended in `tools/spotted_hyena_models.py`, for all three coats, bone names and joints as they were:

- One straight back line from the shoulders to the rump, the chest, waist and rump boxes hung from it; every tuft of the mane rooted 1.5 px in the back
  and reaching back inside the next one, so a bent neck fans them apart without showing sky.
- A thick base between the neck and the chest, the withers as wide as the chest, the belly level; no two boxes' sides or tops in one plane (they flicker).
- `SOFT` there: the back bends at the chest, the hips and the neck like a hose (`docs/plans/soft-spine.md`). `RIDES`: each tuft keeps its shape and
  turns with the spot of the back it is rooted in.
- The films draw both (`Soft` in `tools/hunt_film.py`), and so does the game: the body plan's `"soft"` and `"rides"` (the maker writes them from the two
  tables), drawn by `SoftMesh`. `python tools/soft_joints_game.py golden` writes the poses `SoftMeshTest` holds the game to: run it when the model changes.

## In the game (24 December 2026, on the user's "Yes! Thats perfect build it")

All sixteen. `IdleMoments` (savanna, `animal`) is the part both animals share, for the next animal too: a table of moments with weights, the walk up of a pair,
the breaking off. `SpottedHyenaMoments` and the top of `GemsbokEntity` hold the tables. Every number is Claude's pick.

- **When.** The start of a calm pause may put one moment into it; the pause then begins again, so the dice for sniff, sit, laugh and walk are as they were.
  Grown hyena 1 pause in 6, cub 1 in 3, gemsbok 1 in 4, with a rest after each (20 s, gemsbok 12 s), never the same twice running. `flies` comes the most,
  `roll_back` the least. Half the grown hyenas yawn and stretch as they get up at dusk. By day a lying cub gets up to play now and then (about every 75 s),
  mostly to climb on a resting grown one.
- **Room.** Alone: flat open ground round it. A pair: a free partner within 9 blocks and flat ground for the scene. The two may be a quarter off the sizes
  the scene was made for (a cub outgrows its scenes with grown ones at about two days); while it plays each is drawn at just those sizes, eased in and out.
- **Broken off** at once by anything that presses (a fright, a hurt, food, a hunt), for both of a pair.
- **`cub_shy`** needs a small plant without a body (grass, a flower) within 5 blocks; it rustles at the clip's two gusts. It does not bend.
- **The stick.** The cub noses at the ground and comes up with it; after the game it chews it up. Broken off, the stick snaps and is gone. Nothing is dropped.
- **Sounds** are Minecraft's and the hyena's own; the cub's whoop is a dog's whine, high. No recording of a cub's whoop has been looked for.
- **Tests**: `aHyenasIdleMomentsPlayToTheirEnd`, `aCubClimbsOnARestingOneAndAHurtEndsAGameForBoth`, `aGemsboksIdleMomentsPlayToTheirEnd`.

**To see one at will**, on flat open ground: a tag makes an animal do that moment at every pause. Stand still for ten seconds (it backs off from one who
moves near it), 8 blocks off for the hyenas, 20 for the gemsbok.

- Hyenas by night (`/time set 14000`): `/summon antcolonies:spotted_hyena ~8 ~ ~ {young:false,Tags:["idle.roll_back"]}`; also `idle.scratch_ear`,
  `idle.yawn_stretch`, and `idle.greet` with a second grown one beside it.
- Cubs by night: `/summon antcolonies:spotted_hyena ~8 ~ ~ {young:true,Tags:["idle.cub_stick"]}`; also `idle.cub_doze`, `idle.cub_whoop`, `idle.cub_shy`
  (by grass), `idle.pester` (a grown one beside it), `idle.cub_tug` (a second cub beside it).
- By day (`/time set 6000`): the same cub with `idle.cub_climb`, a grown one beside it, both lying.
- Gemsbok in the morning (`/time set 1000`): `/summon antcolonies:gemsbok ~20 ~ ~ {young:false,Tags:["idle.flies"]}`; also `idle.shake`, `idle.scratch_horn`,
  `idle.nudge` (a second grown one beside it), and `idle.calf_play` with `young:true`.

If liked: the same for the other animals.

## Lions (24 December 2026, the user: "the licking there paw", "feel alive with idle animations", "the cubs playing together so its more smooth and natural")

Lying moments for lion, lioness and cub, each from `rest` to `rest`. Maker: `tools/lion_idle.py`.

| Clip | About | The story |
|---|---|---|
| `groom` (replaces the old one) | 9.6 s | It looks at its paw, lifts it, licks it, wipes it over the closed eye twice, licks again, then something catches its eye: it looks up, the paw forgotten in the air, the tip of the tongue still out |
| `rest_flies` | 6.2 s | Ears flick, the tail whips, a fly on the nose: cross-eyed, a shake of the head, a sigh |
| `rest_yawn` | 10.4 s | A huge yawn, a smack of the lips, the head sinks onto a paw; one eye and one ear check |
| `rest_roll` | 12.0 s | Over onto its back, a wriggle, a look at the world upside down, one paw stretched up that flops |

The cubs' games, same names in the game as before. Maker: `tools/lion_cub_play.py`. `cub_pounce_tumble` 9.0 s, `cub_box_flip` 9.0 s, `cub_tail_stalk` 10.6 s
(were 3.5 s each); `play_wrestle` 5.0 s is now one cub's "come and play!" before another (a bow, a hop, a bow, a hop, a look).

**In the game (24 December 2026, the user: "Put them in").** Numbers are Claude's picks. A grown lion lying at its bed does something every 30 to 70 s
(before: 90 to 200): `LionGoals.restMoment`, by weight flies 6, groom 5, yawn 4, roll 3, a stretch 2, a sit 2, never the same twice running. A cub plays
every 20 to 40 s and one time in three does a lying moment instead. The roll needs its left side free; with a player it minds near by a lion only shoos its flies.
Seen on demand, for any lion lying by day with no prey near: the tag `idle.groom`, `idle.rest_flies`, `idle.rest_yawn` or `idle.rest_roll` (`/tag @e[type=antcolonies:lioness,limit=1,sort=nearest] add idle.groom`);
a cub's game: `play.duet.cub_pounce_tumble`, `play.duet.cub_box_flip`, `play.duet.cub_tail_stalk` on the cubs.
Making them again: `python tools/lion_idle.py bake`, `python tools/lion_cub_play.py bake`, then `tools/duets.py write` and `tools/spots.py write` for the lions.
