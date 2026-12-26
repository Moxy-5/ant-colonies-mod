# The driver ants' clips: how to use them

For the programmers of part 1 (bodies), part 3 (cubes) and part 4 (home). The task is part 2 of `README.md`; each clip's story is in `docs/plans/driver-ants-ten/`.

## How to read this page

- **Distances** are in blocks (30 mm of ant), as drawn for an ant of the film's length: small 3.54 mm, medium 6.08, soldier 11.36, queen 42.06. For a longer or shorter ant they grow or shrink with her.
- **Seconds** count from the clip's own start. The game first blends into a clip for 3 ticks (0.15 s), so add that to the tick at which you start it. (Read in the code, not measured.)
- **Left and right** are the ant's own true sides, in this page and in clip names (`turn_l`, `walk_lost_l1`). **The bones in the files are named the other way round:** `leg_l1` is her right front leg. The body plans swap them; nobody else needs to.
- **Loop** goes round and round. **Once** plays through and holds its last frame until another clip is asked for.
- S, M, So, Q: small, medium, soldier, queen.
- **"Middle"** is the entity's own place (x, z).

The files: `savanna/src/main/resources/assets/antcolonies/animations/entity/driver_ant_<name>.animation.json`, for `small` (77 clips), `medium` (74), `soldier` (62), `queen` (8), `grub` (6), `grub_mature` (7), `grub_hatchling` (2).

## Making them again, and checking them

Never edit the animation files by hand. All commands from the project's folder:

| Command | What it does |
|---|---|
| `python tools/driver_ant_clips.py` | makes and writes every clip |
| `python tools/driver_ant_clips.py medium dig 'guard*'` | only these ants and clips (names or patterns) |
| `python tools/driver_ant_clips.py stands` | who stands where (section 3) |
| `python tools/driver_ant_clips.py checks` | prints the `"checks"` part that each body plan needs |
| `python tools/driver_ant_clips.py draft <folder>` | copies part 1's models, textures and body plans out of another copy of the project, with the `"checks"` part put in |
| `python tools/clip_check.py driver_ant_medium` | the offline check of all her clips |

- `clip_check.py` needs the model, and the `"checks"` part in the body plan: which feet are in the air on purpose. **Part 1's body plans do not have that part yet;** paste it in from `checks`.
- **What `draft` copies is never committed from this branch.** Those files are part 1's.
- The grubs have no body plan, so `clip_check.py` cannot check them.

## 1. What the game plays by itself, and how to start the rest

The shared code is `AbstractAntEntity` (`usualClip`, `activityClip`, `wholeBodyClip`) and `AntAnimationController`.

| Clip | When the shared code plays it | What it needs |
|---|---|---|
| `idle`, `walk_slow`, `walk`, `walk_fast` | standing; walking, the walk picked by her speed | nothing |
| `turn_l`, `turn_r` | she turns on the spot | nothing |
| `walk_lost_*` | she walks with one or two legs gone, at any speed | nothing |
| `death` | she dies | done in part 1 (`DriverAnt.specialAnimation`) |
| `carry` | the head only, over any walk or stand, while `getLoad()` is not empty | `hasWorkClips()` true |
| `dig` | activity `ACTIVITY_DIG` | `hasWorkClips()` true. **But see below** |
| `groom_antenna_l`, `_r`, `_both` | activity `ACTIVITY_GROOM_L`, `_R`, `_BOTH` | `hasGroomClips()` true (it follows `hasWorkClips()`) |
| `look` | `setNoticing(NOTICE_LOOK)`: noticing a player, her head turned to the player as well | nothing. **Not the reason this clip was made for** |
| `clamp_hold` | `isClampingOn()` | `hasClampClips()` true |

Part 1's ants turn on none of these switches yet. **Every other clip has no caller.** Ways to play one by its name:

- **`specialAnimation()`**: the subclass gives back a clip; body and head play it whole, at the speed it was made. The choice must be synced to the client.
- **`playAttack(new Attack("bite", ticks))`** on the server: the name is synced, and the clip is dropped after that many ticks.
- `Clips.of(...)` gives a clip's length in ticks and its `RawAnimation`, read from the file. Do not type lengths into Java.
- **To look at one:** `/summon antcolonies:driver_ant_medium ~ ~ ~ {NoAI:1b,BodyLength:6.08f,CustomName:'"film:dig"'}`. A name `film:<clip>` plays that clip for ever, also the ones that are meant to play once.

Things that will go wrong if you do not know them:

1. **`dig` as an activity plays at each ant's own pace,** 0.88 to 1.12 times as made, and her head at another pace than her body. The cubes would break at the wrong second and her jaws would drift away from her feet. Start it as a whole-body clip, or add it to `isMadeSpeed`. The same is true of `look`.
2. **The shared cleaning time is too short.** `GROOM_ONE_TICKS` is 52 and `GROOM_BOTH_TICKS` 104; these clips last 114 and 225 ticks. `GroomGoal` would cut them in the middle. It also starts by a chance roll, which these clips must not.
3. **Only the walks, `walk_lost_*` and the turns keep pace with the ground.** `side_l`, `side_r`, `limp`, `walk_drag` and `walk_pair` have a `stride` note too, but nothing calls `keepPace` for them. (The last three have no `swap` note on purpose: they come in with the usual blend, and the two of a pair start together.) Either that is added, or the ant must move at exactly the speed in the table in section 4, or her feet slide.
4. **The same clip asked for twice in a row does not start again.** Something else must play in between.
5. **Order, first wins:** `film:` name, paralysed, clamped on, carried, attack clip, `specialAnimation()`. So an attack clip or `clamp_hold` hides `death`: end them when she dies.
6. **Do not ask for clips she does not have:** `sleep`, `sleep_twitch`, `idle_hot`, `walk_hot`, `look_wary`, `freeze`, `peek`, `groom_nestmate`, `gland_dab`, `carried`, `paralysed`, `paralysed_fall`, `walk_clamped_*`, `clamp_twist_l`, `clamp_twist_r`. So no naps, no heat and no cleaning of nestmates in her species file. The queen has no `walk_lost_*`.

## 2. Every clip

The reason is something she senses. **Never a random roll.**

### Going about

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `walk_slow` | S 0.36, M 0.56, So 1.0 | loop | she walks slower than 0.45 of her usual pace: S 0.29, M 0.40, So 0.34 blocks a second | short steps. Changes to the next walk in step, by itself. The usual paces (S 0.65, M 0.90, So 0.75) are part 1's; when they change, change `GAME` in the tool and make the three walks again |
| `walk` | S 0.24, M 0.36, So 0.66, Q 1.0 | loop | she walks at her usual pace. The queen: at any pace | the approved walk |
| `walk_fast` | S 0.185, M 0.27, So 0.43 | loop | faster than 1.3 times her usual pace, S 0.85, M 1.17, So 0.98: a hurrying sister touched her, food, an alarm | longer steps, body low |
| `turn_l`, `turn_r` | S 0.24, M 0.36, So 0.66, Q 1.0 | loop | she lost the trail, or was called back | one play turns her 34 degrees (soldier 27, queen 14) |
| `side_l`, `side_r` | S 0.24, M 0.36, So 0.66 | loop | the digger is done with one column of cubes and goes to the next | small steps to her side, face to the wall |
| `limp` | S 0.56, M 0.7, So 1.03 | loop | her health is low (say under a third), until she has healed | the left front foot held up; she dips towards it. Today the game plays the plain walk instead |
| `walk_lost_*` | S 0.3, M 0.45, So 0.825 | loop | legs are gone. 21 clips: one leg (`walk_lost_l1`) or two (`walk_lost_l1_r2`) | shorter steps, the stump up, a small sag to the gap |

### Standing

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `idle` | S 8.64, M 12, So 16.2, Q 10 | loop | no job, and nobody touches her. The queen: whenever she stands | rest, breathing, feelers by turns |
| `look` | S, M, So 3.6 | loop | she has just stopped, lost the trail, or something near her changed | the ground to her left 0.4 to 1.2, the air to her right 1.5 to 2.5, the ground before her from 2.9. Play it once, from standing to standing |
| `groom_antenna_l`, `_r` | S, M, So 5.7 | once | that feeler is dirty: she touched the ground many times, dug, or ate | foot up 0.2 to 0.56, draws it through 0.84 to 1.8, tries it on the ground, dead still 2.72 to 3.2, once more 3.58 to 4.58, foot down 5.2. Then `idle` |
| `groom_antenna_both` | S, M, So 11.25 | once | both are dirty | the left one, then the right one from 5.55 |

### Digging

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `dig` | M 3.95 | loop | she is a digger, and marked cubes are in reach of her front feet | feels the wall, **bites 0.95**, strokes from 1.57 every 0.17, **two cubes, one above the other, break at 2.25**, last stroke 3.27. Then `side_l` or `side_r`, or a step forward |
| `dig` | S 2.87 | loop | the same | **bites 0.79**, strokes from 1.31, **one cube breaks at 1.73**, last stroke 2.30 |
| `dig` | So 5.0 | loop | the same, but only now and then | knocks twice with her shut jaws at 0.15 and 0.45, **bites 1.25** up to her face, wrenches at 1.67, 2.09 and 2.53, **a chunk of four cubes cracks out at 3.20** |
| `dig_shake` | S, M 1.12, So 1.3 | once | a clod came down on her head: only when a cube was dug from under another one, and rare | after `dig`. She is still, a feeler goes up to it, **it flies off at 0.67 (soldier 0.73)** |
| `load` | S, M 3.45 | once | loose soil lies behind a digger, and her jaws are empty | feels the pile, five hugs 0.95 to 2.07, **jaws shut 2.68, the load comes up from 2.76**. Then she turns, and walks with `carry` |
| `call` | S, M, So 2.6 | once | she digs, and more soil lies behind her than those who come can take | made in `tools/driver_ants_nest_moves.py`. She stops, a feeler goes back to the soil 0.2 to 0.4, rears up by 0.72, jaws open, waves both feelers out of step, **others hear it at 0.95**, down again at 2.3. Then she digs on |
| `duck` | S, M 1.2 | once | crumbs hit her at the pile while a digger throws | **they hit her at 0.1**: down, feelers back; one feeler forward again from 0.5. After `load`, before she turns |
| `pull` | S, M 3.95 | once | rare: the soil is hard, or there are roots | feels, **jaws shut 1.36**, three pulls, **it gives at 3.42**. She ends a small step back, the crumb in her jaws |

### Carrying dirt

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `carry` | S 0.24, M 0.36, So 0.66 | loop | something is in her jaws | head and feelers only, over the walk or the stand: head high, feelers round the load |
| `drop` | S, M, So 1.5 | once | she is at the heap with a load | lowers it, **jaws open 0.58 to 0.71, let the load go at 0.65**, lifts her head from it and feels with one feeler that it lies. Then back |
| `drop_wipe` | S, M 2.75 | once | the same, and the soil is wet (rain, or water near). The rarer one | opens as `drop`, but **from 0.65 the crumb hangs on her left jaw**; a feeler touches it 1.1, the foot strokes 1.65, **the second stroke takes it off at 2.13** |

### Meeting

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `greet` | M and S 2.45 | once | a medium and a small one of one colony walk head on, feelers about to meet, on a quiet trail, jaws empty | both start together. Feelers meet 0.05 to 0.49; the medium one touches her face at 0.82 and 1.04; the small one answers at 1.38 and 1.64; the medium one once more 1.92 to 2.06. Then they walk round each other, each to her own right |
| `greet_last` | S 1.15 | once | after a `greet`, if nobody is close behind the small one | the small one has gone round, stopped and turned back: one feeler lies on the tip of the big one's belly 0.3 to 0.69. **The medium one must stand still for that time.** Then she hurries on |
| `greet_pass` | S, M, So 0.95 | once | the same meeting on a busy trail (others close behind), or with a load in the jaws | nobody stops. Head and feelers only, over the walk. The left feelers touch 0.35 to 0.44 |

A stranger's smell at the first touch leads to an alarm, never to one of these.

### On guard (the soldier)

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `guard`, `guard_b`, `guard_c` | So 12, 13.6, 10.8 | loop | **played by `DriverGuardGoal`:** the queen waits outside while the first room is dug | six feet planted, head a little up, jaws a little open, a slow breath, each feeler goes from spot to spot for itself, once in a loop she leans her weight to one side for 4 s, and once or twice she slowly turns her head to a side and back. Three of the same stand, unlike in length, breath and feelers, so that no two side by side move alike |
| `guard_up` | So 2.35 | once | something that is not family comes near her post, or a sister's alarm | feelers stop dead 0.05, feet apart from 0.57, she rises from 0.83, jaws open at 2.0. Then `guard_hold` |
| `guard_hold` | So 1.8 | loop | it is still there | up, quite still but for the breath in her back end |
| `guard_ask` | So 5.5 | once | a colony ant bumps into her, or passes close by, while she is up | her left feeler comes down by 0.8, waits, touches the small one's forehead at 3.16 and 3.6, and goes up again. From `guard_hold` to `guard_hold`; `guard_down` fits after it too |
| `guard_asked` | S 1.45 | once | she is that ant | **begins 2.6 s after `guard_ask`**. Stretches up, is touched at 0.56 and 1.0, comes down and goes on |
| `guard_down` | So 2.55 | once | it has been gone for a few seconds | jaws shut by 0.75, body down by 1.45, head last, feet home by 2.45. Then `guard`. (Made for the film's stand, head low and jaws shut; `guard` is plainer since 23 December: the blend has to bridge about 14 degrees of the head) |

**The watch round the waiting queen (23 December).** `DriverGuardGoal`, for soldiers only, from the moment the queen stands at her waiting place until the
room is ready. Each takes a block 1.4 to 2.3 away from the queen's, as far as can be from the other guards, never on the queen's way to the hole, the slope, its
mouth, the carriers' way out or beside the mouth toward the tree (the first soil is let go there), and faces outward (up to 20 degrees off). They stay when the queen is moved a step aside and walks back. She herself stands still once she is there: the others make room for her, never she for them (`DriverQueenGoal.await`). No way there: she strolls on and asks again 10 seconds later. She stands 1 to 3 minutes, strolls a
moment, and takes a place anew. **An ant who plays a clip is never called to dig or carry** (`isActing` in those goals), so she looks herself every 2 seconds: when every small and
medium ant is at work and there is still something to do, she leaves her post and helps. Struck, she flinches and her watch is over. A quiet loop is held by asking for the same clip
again a tick before it ends: its name does not change, so the players' games never start it anew. Film: `python tools/driver_ants_queen_guard.py film OUT.mp4`.
*Read:* army ants' guards stand at the edge of the column facing outward, a high share of them big ones, for seconds to over an hour; the longer the queen is held up the more there
are; they rear up only when much excited (Rettenmeyer 1961, on *Eciton*, not on ours). Driver ants' guards hold the head up and the jaws wide (Braendle 2003 citing Gotwald 1995),
and bigger ones are commoner near the nest (Braendle 2003). Nobody seems to have described the guards of a waiting *Dorylus* queen. *Ours:* the ring, its distance, all times, jaws only a little open while all is calm, three soldiers of twenty.

### Biting

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `bite` | So 1.58, S and M 1.06 | once | something touches her feeler, or a foe or prey is in reach | gathers, lunges, **jaws snap shut: soldier 0.78, workers 0.46**, and she settles. It ends in the pose `clamp_hold` begins with |
| `clamp_hold` | S, M, So 1.6 | loop | the other end pulls | three uneven tugs, at 0.12, 0.62 and 1.02 |
| `clamp_lifted` | So 4.7 | once | it is stronger than she is and pulls hard. Once in a hold is enough | all her weight on it, it springs back at about 1.67, she treads the air, all feet down again by 3.9. Her jaws never open. It ends as `clamp_hold` begins; `let_go` fits after it too |
| `let_go` | So 2.35, S and M 1.6 | once | it pulls no more: still, dead or gone | begins as `clamp_hold` does; **jaws open: soldier 0.95, workers 0.45**. Turns her head away |

What she does to the player: not decided.

### Hurt

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `flinch_l`, `flinch_r` | S, M, So 0.5 | once | she lost health; `_l` for a blow from her left | down and away at once, up again by 0.5. It moves her legs too, so **she must not walk on for that half second** |
| `death` | S, M, So 1.0, Q 1.2 | once | she dies | workers and soldiers roll on to their right side and fold up; the queen sinks where she lies |
| `death_long` | S, M, So 4.4 | once | a body that may lie longer. Nobody uses it yet | the same, slowly; one feeler is the last to move |

### A big load for two

`grub_mature` has the same clip names; its clips lift and drag it. Start them in the same tick.

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `lift` | M 1.95 | once | she carries the order to move this grub, and her feelers touch it | she already stands over it. Takes it by the neck 0.6, braces, it comes up 1.1 to 1.65 |
| `walk_drag` | M 0.40 | loop | the load is longer than what one can hold clear | the back end drags |
| `pair_start` | M, S 2.65 | once | a free small worker's feelers met the dragging end; only when a pair has just formed | the small one has the end at 0.25 and lifts it by 0.55; two steps out of time at 0.8 and 1.75 |
| `walk_pair` | M, S 0.37 | loop | the two carry it | in step |
| `set_down` | M, S 2.75 | once | they reached the brood place | they stop by 0.15; the small one lets go at 0.75, the leader at 1.75, who feels it once. Then she walks on over it |

The same with food instead of a grub: the ants' clips fit, the food needs a neck and an end at the same places (not made).

### Brood

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `idle` | all three grubs 5.2 | loop | she is fed | lies and breathes; the middle one (`grub`) on her side |
| `wake` | `grub` 1.3 | once | she gets hungry | rolls over, head up by 0.9. Then `beg` |
| `beg` | all three grubs 4.2 | loop | hungry, and nobody has touched her | head up, searching |
| `feed` | S 3.75 | once | a nurse with food smells a begging grub and has come to it | touches her at 0.25, holds the crumb out 1.15, **lets go at 2.15** |
| `eat` | `grub` 4.1 | once | the nurse's touch; starts with `feed` | goes still at 0.25, takes the crumb, **it is gone at 3.05**, a swallow runs down her |
| `feed_held` | S 4.3 | once | her feeler is still on the grub as the grub finishes. Not after every meal | the feeler is caught 0.45, she pulls once from 0.85, waits, it slides free 3.45 |
| `hold_on` | `grub` 5.0 | once | the same; starts with `feed_held` | holds the feeler, falls asleep, rolls back on her side. Then `idle` |

`eat` is 0.35 s longer than `feed`. `feed_held` and `hold_on` begin when `eat` ends; the nurse holds the last frame of `feed` until then.

### The queen

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `lay` | Q 4.9 | once | the colony lays an egg now | shiver 0.1 to 0.9, two waves down the belly, the tip is down by 1.7, **the egg slides out 1.8 to 2.55 and lies at 2.75**, the tail goes up and down again. Between two `idle` |
| `egg_take` | S 3.3 | once | she smells an egg that nobody has | pats it 0.2 to 1.0, almost takes it, strokes it again 1.55 to 2.35, **has it at 2.7** and lifts it by 3.1. Then she walks off with it, `carry`, to the brood |

No nurse near: the queen still lays, and the egg waits.

### Life in the nest (23 December, made for `nest-plan.md`)

Not from a film: made in `tools/driver_ants_nest_moves.py`, those for the nurses in `tools/driver_ants_care.py`; `python tools/driver_ants_nest_films.py clips OUT.mp4` films them all, `life OUT.mp4` a scene in the room. Look a clip up with `DriverClips.or(ant, wanted, standIn)` and its moments with `DriverClips.at`; the moments are marks in the clip files, so no seconds are typed in Java.

| Clip | Who: seconds | | Reason to play | What happens, before and after |
|---|---|---|---|---|
| `dig_down` | M 3.95, S 2.87 | loop | a digger on a slope, the cubes lie in the ground before her feet | the swipe, struck down: feels the ground, bites into it 0.95 (S 0.79), nose down and back end up, **the cubes break at 2.25 (S 1.73)**, and she reaches down into the hole. Mark `break`. Then a step. Before the break her front feet press up to 0.11 of a pixel into the floor |
| `pick_up` | S, M, So 1.4 | once | a crumb lies before her jaws, and they are empty | two touches of the feelers, **jaws shut on it at 0.60** (mark `up`), the head comes up too far, sinks under the weight, a foot stands anew. Ends as `carry` holds her head: then walk with `carry` |
| `lay_down` | S, M, So 2.35 | once | she is back with food and her feelers reach the brood | a feeler finds the grub 0.22, she lowers the crumb, **lets go at 0.80** (mark `go`), pushes it a little nearer with shut jaws 1.40, touches the grub twice more 1.52 to 1.88. Ends standing |
| `press` | S, M 5.4 | loop | she is one of those round the queen, and stands at her side | quite still, brow against the queen; the back end breathes, once a feeler slips and is laid back. All `press` clips begin and end in this pose. **Leave it only when a round ends**: in the middle of one she leans on another foot. Coming from `idle` her front feet are 0.02 blocks nearer: ask for `press` as she arrives from the walk, then nobody sees it |
| `press_feel` | S, M 2.7 | once | she has just come to the queen, or the queen moved | one feeler goes up her side in small touches, the head follows. Then `press` |
| `press_clean` | S, M 4.25 | once | the queen has laid, or nobody has cleaned this side for a minute or two | short upward strokes with the mouth: three, two, one long one. Then `press` |
| `press_foot` | S, M 3.75 | once | a sister pushes in beside her, **on her left** | gives way, lays a front foot on the queen, it slips 1.1 to 1.3, the second time it holds 1.66 to 3.0, and she takes it down. Then `press` |
| `pass_loaded` | S, M, So 0.95 | once, **head only**, over the walk | she carries something, and one comes toward her, close by on her left | jaws stay on the load; only the near feeler goes out, touches at 0.35 to 0.44, and comes back |
| `pass_smell` | S, M, So 1.4 | once, **head only**, over the walk | the same meeting, for the one with empty jaws | touches at the same time, then her head stays turned after the food until 0.95, and she walks on |
| `feed_mouth` | S, M 3.8 | once | a hungry grub, and nothing to lay down for it (`feed` is with a crumb) | feelers sweep over the grub, it lifts its head, **mouth on mouth from 1.05 to 2.87**, a small jerk back. Begins and ends standing. Start both on one tick |
| `feed_mouth_grub` | `grub` 3.8 | once | the grub's half of it | lifts its head to her, small uneven pulls while it drinks, two swallows run down it, and it sinks back. Begins and ends in its `idle`: from `beg` its head would jump |
| `egg_carry` | S 1.92, M 2.88 | loop, **head only**, over the walk | she carries an egg, not food | the egg held high and close, the feelers folded round it. One play is 8 strides |
| `egg_turn` | S, M 3.5 | once | a nurse at the eggs with nothing to carry: now and then | feels the egg, **has it at 0.88** (mark `up`), lifts and turns it, **puts it down at 1.90** (mark `go`), begins to go, and feels it a second time |
| `groom_sister` | S, M 4.8 | once | nothing else to do, and one stands still beside her | feeler tips close together at her jaws, uneven licks along the other one's head |
| `groomed` | S, M, So 5.25 | once | the other half: she is the one being cleaned | sinks a little and keeps quite still, a feeler gives under the licks. Start `groom_sister` 0.25 after it |
| `doze_down` | S, M, So 2.35 | once | long nothing to do, in the room, nobody near who pushes | feelers fold, the body sinks. Then `doze` |
| `doze` | S, M, So 7.2 | loop | she sleeps | flat on the ground, knees high; a slow breath, once a feeler quivers |
| `wake_other` | S, M 2.95 | once | one lies asleep in her way, or work has come | feels, waits, **strikes harder at 1.40** (mark `touch`), and waits for an answer |
| `wake_up` | S, M, So 2.65 | once | she slept and was touched (at the other one's `touch`), or a foe is in the nest | one feeler answers at 0.30, then the head, then the legs. Ends standing |
| `notice_l`, `notice_r` | So 2.85 | once | a soldier at rest: somebody goes by on that side | a feeler, then only her head turns, 33 degrees, stays, and turns back |
| `touched_l`, `touched_r` | Q 3.4 | once | somebody touched the queen's head or front legs on that side; not more than once in half a minute | the near feeler goes out and comes down on the little one, then slowly the heavy head turns to her. Ends in `idle` |

**The two head-only meetings need a line in `DriverAnt.greets()`:** it now plays `greet_pass`, and nothing when her jaws are full. Wanted: `pass_loaded` if her jaws are full; `pass_smell` if the other one's are and hers are not; else `greet_pass`.

**The queen lying and breathing** is her `idle`, **laying with the nurse who takes the egg** is `lay` with the small one's `egg_take`: both were there already and are kept. **The queen being fed was left out on purpose:** nobody has ever seen workers of army ants feed her.

**A soldier's load** has to be about 7 units wide (twice a worker's crumb for her size) or it hangs between her open jaws and touches neither.

**The grub's own clip shows only where a grub is drawn as an entity of its own.** If the brood heap draws its grubs together, play `feed_mouth` at one that lifts its head, or leave the clip out there.

## 3. Who stands where

From `stands`. Each row counts from the **first** ant's middle and heading. "Turned" is how far the second one's heading is turned to the first one's right.

| Scene | First | Second | Ahead of the first | To her left | Turned | Starts later by |
|---|---|---|---|---|---|---|
| `greet` | medium | small | 0.136 | 0.055 | -171.5 | 0 |
| `greet_last` | medium, **where she stands when she is touched** | small | -0.168 | 0.041 | 58 | about 4.05 after `greet` began |
| `guard_ask` | soldier | small, `guard_asked` | 0.115 | 0.089 | 100 | 2.6 |
| `lift` | medium | `grub_mature` | 0 | 0 | 0 | 0 |
| `pair_start` | medium | small | -0.059 | 0 | 0 | 0 |
| `walk_pair`, `set_down` | medium | small | -0.0585 | 0 | 0 | 0 |
| `pair_start`, `walk_pair`, `set_down` | medium | `grub_mature` | 0 | 0 | 0 | 0 |
| `feed` | small | `grub`, `eat` | 0.103 | 0.014 | 162 | 0 |
| `feed_held` | small | `grub`, `hold_on` | 0.103 | 0.014 | 162 | 0 |
| `lay` | queen | the egg | -1.033 | 0.014 | 1.6 | lies at 2.75 |
| `lay` | queen | small, `egg_take` | -1.093 | -0.038 | -47.9 | 3.15 |

- **`greet_last`:** she has walked 0.146 blocks on since `greet` began; the row counts from where she is when the touch comes.
- **The load lies on the leader's own place and heading;** its clip puts it under her. Move the load with her.
- **Size of the grubs in these scenes:** `grub_mature` drawn at 0.5 (0.112 blocks long), `grub` at 0.56 (0.079). At another size the jaws miss it.
- `greet_pass` is not in the tool. In the film, at the touch: the other one is 0.13 to 0.09 ahead and 0.11 to 0.12 to her left, heads opposite, both walking at the film's pace.

**At the queen's side** (`press*`): the ant faces the queen's middle line at a right angle, best from 0.50 to 0.60 blocks **behind the queen's middle**, good to 0.75, on either side of her. Her own middle is **0.179 blocks (medium), 0.161 (small)** from that line. The clips follow the queen's round side there; nearer her head or tail she is thinner and they do not reach her.

**At a crumb:** `pick_up` finds it 0.105 blocks ahead of a medium one's middle, 0.062 of a small one's, 0.215 of a soldier's; `lay_down` leaves it 0.094, 0.056 and 0.197 ahead. The grub she feels for in `lay_down` lies just beyond: its near side 0.123 (M), 0.073 (S), 0.244 (So) ahead. The bone `carry` is a little nearer to her than the crumb lies (0.101, 0.061, 0.207): handed over at the mark, the crumb jumps by a tenth of a pixel, which nobody sees.

**Two of them in the room.** Each row counts from the middle and heading of the first, whose clip is named first; the second stands on her **left** and faces her, turned 90 degrees to the right.

| Scene | First | Second | Ahead of the first | To her left |
|---|---|---|---|---|
| `groomed`, `groom_sister` | medium | medium | 0.040 | 0.110 |
| | medium | small | 0.040 | 0.073 |
| `wake_up`, `wake_other` | small | small, medium | 0.031 | 0.071, 0.108 |
| | medium | small, medium | 0.042 | 0.087, 0.130 |
| | soldier | small, medium | 0.077 | 0.111, 0.154 |
| `touched_l` | queen | small | 0.62 | 0.145 |

`touched_r` is the same on her right. `pass_*`: both walk, heads opposite, the other one's middle line 0.12 to the left (a medium and a small one; nearer, their legs go through each other). `feed_mouth`: the grub, drawn at 0.56 as for `feed`, 0.100 (S) or 0.131 (M) straight ahead of the nurse, turned 196 degrees to her right. `egg_turn`: the egg lies lengthwise, its middle 0.078 (S) or 0.115 (M) ahead, the size it has in `lay`; in `egg_carry` its middle is 0.011 (S) or 0.002 (M) before the bone `carry`.

**At the ground she digs** (`dig_down`): the near edge of the cubes is 0.070 blocks (medium), 0.042 (small) ahead of her middle; before 2.25 (1.73) nothing of her but the jaws' tips goes below the floor, after it her front feet reach into the hole.

**At the wall:**

| | Her middle from the face she digs |
|---|---|
| small | 0.047 |
| medium | 0.080 |
| soldier | 0.174 |

In the film (medium, a tunnel 8 pixels wide), counted from the wall: the digger 0.08, the middle of the pile 0.33, the carrier 0.51, facing the wall too, across the pile. The digger stands 0.047 to the side of the tunnel's middle, on the side she digs. Between her two columns she goes 0.094 sideways: three plays of `side_l` or `side_r`, about 1.1 s. With the 3.95 s of `dig` that is the bite about every 5 seconds the home counts with.

## 4. What the code must do

**Cubes (part 3).**
- Break them at the second in the table: `CubeDig.dig` with both cubes in one call for the medium one, one for the small one, four for the soldier.
- No whole cube flies: bits of 2 pixels come loose with each stroke and come to lie as they are (no cracks, no crumbs any more: `nest-plan.md`, section 15).
- The crumbs shoot low under her belly on to the pile behind her. In the film 63 crumbs stand for two cubes, and land 0.54 to 1.5 after the break.
- The pile is a thing of its own that grows and shrinks. Its place must stay free.

**The load in the jaws.**
- Every grown ant's model has a bone `carry` between the jaws, on the head. No clip moves that bone itself.
- `load`: until the jaws shut (2.68) the load is **not** at the bone. It lies on the ground, its middle 0.118 ahead of a medium one, 0.070 ahead of a small one. It appears at 1.15 at a third of its size and grows with the hugs to its whole size at 2.3. From 2.68 it is drawn at `carry`.
- The film's load, medium: about 0.08 wide, 0.055 high, 0.06 long.
- `pull`: a single crumb, at `carry` from 3.42; with the pulls it already shows in the hole. `drop`: take it off the bone at 0.65, let it roll. `drop_wipe`: hang it on her left jaw from 0.65 to 2.13.

**Other things that appear or go.** The clod on her head for `dig_shake` (in the film it lands 0.3 after the cubes break). The crumb of food at the nurse's `carry` from the start of `feed`, the grub's from 2.15, gone at 3.05. The egg from 1.8 to 2.75 in `lay`, then at the nurse's `carry` from 2.7 in `egg_take`. The blade of grass of the bite film is only for the film.

**The seconds.** The moments the game needs are marks in the clips themselves (`MARKS` in the tool): `break` in `dig` and `dig_down`, `up` in `load`, `pull` and `pick_up`, `go` in `drop`, `drop_wipe` and `lay_down`, `up` and `go` in `egg_turn`, `touch` in `wake_other`, `give` in `feed`, `out` in `lay`, `has` in `egg_take`. `DriverClips.at` gives them in ticks, the 3 ticks of blend counted. Do not type seconds into Java.

**Move her between clips.** A clip never moves the entity. Where its first or last frame stands off her middle, walk her in to there. At the end move the entity by the end's offset, spread evenly over the 3 ticks of the blend into the next clip, or she slides back:

| Clip | At the start | At the end |
|---|---|---|
| `greet`, medium | 0.017 behind | 0.008 ahead, 0.021 to her right, turned 11 degrees right |
| `greet`, small | 0.018 behind, turned 11 degrees left | 0.013 ahead, 0.023 to her right, turned 10 degrees right |
| `greet_last` | 0.029 behind, turned 13 degrees right | turned 23 degrees right |
| `guard_asked` | 0.006 behind, turned 10 degrees left | turned 4 degrees left |
| `pull` | in place | medium 0.022, small 0.013 behind |
| `pair_start` | in place | 0.036 ahead, both; the grub too |
| `egg_take` | 0.016 behind | 0.006 ahead |
| `feed_held` | 0.004 behind | 0.011 behind |

(Measured from the clip files: the middle of her six feet against how they stand in the model, and the turn of her body.)

**Two joins that show if nobody minds them.**
- `greet` ends while both are already walking off, at the film's pace, which is a sixth of the game's or less: let them gather speed, or they jerk.
- The jaws of `pull` and `drop_wipe` hold a narrower thing (3.1 units) than those of `load`, `carry` and `drop` (4.6): draw the crumb of `pull` about two thirds as wide as a load, and play `drop_wipe` only after `pull`, or it bites into the load.

**Gaits that do not keep pace by themselves.** Speeds at which the feet stay put when the clip plays as made:

| Clip | Blocks a second | Blocks a play |
|---|---|---|
| `side_l`, `side_r` | S 0.078, M 0.087, So 0.077 | 0.019, 0.031, 0.051 |
| `limp` | S 0.048, M 0.065, So 0.071 | 0.027, 0.046, 0.073 |
| `walk_drag` | M 0.092 | 0.037 |
| `walk_pair` | M and S 0.133 | 0.049 |

These are slow. Part 1 found that a walking ant's motion is dropped below 0.003 blocks a tick (0.06 a second), so the small one's `limp` cannot be walked at that speed; and the game's walks are about four times as fast as the films'. Making the clips faster together with the speed is the way (`keepPace`).

**Ways between the scenes that have no clip** and must be done with the walk and the turns:
- after `load`, `duck` or `pull`: backing off the pile or wall, and turning round;
- one cube forward, when both columns are dug;
- the two ants going round each other after `greet`, and the small one turning back;
- the medium one patting the grub and stepping over it before `lift`, and walking on over it after `set_down`;
- the small one coming up from behind before `pair_start`;
- a fed grub going back to sleep when no feeler is held: only `hold_on` rolls her back on her side.

## 5. Picks, and what is not known

**Our picks, free to change:** the swipe itself (borrowed from Saharan silver ants), its six strokes a second, the cubes a swipe (1, 2 and 4), all timings, the fourth stroke for the small one's cube (the fifth for the medium one) and her 1.2 times quicker dig, the soldier's whole way of digging, the queen's death, the walks with legs gone, the feeler held by the grub, two ants for one grub, the egg's size, health "under a third" for the limp.

**Life in the nest: what is seen on real ants, and what is ours.**
- *Seen:* army ants crowd tightly round the queen and lick and stroke her, mostly on the belly (Schneirla 1944, Rettenmeyer 1963, on *Eciton*); the one who is cleaned keeps quite still, and the cleaner holds her feeler tips by her jaws (Nilsson-Moller 2018); sleeping ants fold their feelers and draw in their jaws, sleep in short naps, sometimes quiver, and are woken by others who bump into them (Cassill 2009, fire ants); eggs are carried in the jaws' tips.
- *Borrowed:* feeding a grub from mouth to mouth is known from fire ants (Cassill and Tschinkel 1995). The grubs of army ants get bits of prey, so `feed` with its crumb is the truer one.
- *Ours:* all timings; the slipping foot in `press_foot`; the feelers of the loaded one and the look back after the food; the second look at the egg; waking a sister on purpose; the soldier who only turns her head; the queen turning her head when touched; laying food down beside the grubs and pushing it nearer.

**Not checked:**
- **Nothing on this page has been seen in the running game.** The clips were compared with the films offline.
- **The digging of the small worker and of the soldier is new and the user has not approved it.** Only the medium one's film is approved.
- **The small one's legs at her game speed.** At 0.65 blocks a second she takes about 15 strides a second, four pictures a stride at 60 frames: they may flicker. If so, a slower small worker is the cure.
- In the short `death` a foot dips up to 0.5 of her own units (less than a tenth of a pixel) into the ground for a moment.
- How many crumbs the game can draw when many dig at once, and how much of any of this shows on so small an ant.
- The queen's belly waves use bone scaling, not tried in GeckoLib.

**Not decided:**
- **Two ants of other lengths.** Part 1 gives every ant her own length (medium 4.4 to 9.0 mm, small 3.0 to 4.8). The table in section 3 is true for 6.08 and 3.54 only; for others the feelers miss.
- Meetings of two medium ones, two small ones, or a soldier: only the passing ones (`greet_pass`, `pass_loaded`, `pass_smell`) exist for a soldier, and `greet` fits only a medium with a small one.
- Which cube a small digger takes first, and how she gets at the upper row; which four cubes the soldier's chunk is.
- How the feeler of `greet_pass` meets the other one at the game's walking speed; the film's is about a quarter of it.
- Clips for the egg, the pupa and the pale young ant: there are none.
