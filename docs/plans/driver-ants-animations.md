# Driver ants: colony life, in animations

Started 22 December 2026. The user said "that sounds perfect" to the four batches below and asked for this file. Films first, game later, as with
Termites 2.0. Nothing is made yet. The way of working is `docs/ANIMATION-GUIDE.md`; this file holds only what is special to these ants.
Real facts: `docs/research/driver-ants.md`. The game side: `docs/plans/driver-ants.md`.

## What the user asked for

- "clean cute animation", "it's the little things genuinely"; strong imagination that brings them to life, "but not too much where it gets cartoonish".
- Fun to see in Minecraft before faithful to every rare fact. Nothing as big as Termites 2.0.
- Colony life only. What they do to the player comes later.

## The feeling

**A huge blind family, always in a hurry, always touching each other.** The termites are careful at home; these never quite stop. The joke and
the sweetness both come from there: everyone is rushing, and everyone still finds a feeler's touch for whoever they bump into.

**Button never lets go.** Astra's grub grows up to be a soldier. As a baby she holds on to her nurse's feeler; grown, she holds on to whatever she
grips. The soldiers' grip is real; the baby's is ours. It shows once or twice in her life, never as a running gag.

## Where the line is

| Alive (yes) | Cartoon (no) |
|---|---|
| A foot lifts, waits, goes back down | A double take, a jump of surprise |
| Feelers wake first, then the head, then the legs | The whole body popping awake at once |
| The big head arrives a beat after the body | Stretching or squashing a body part |
| A second check of the egg before leaving | Nodding, shrugging, waving, looking at the camera |
| One small sag when a weight settles | Bouncing, wobbling, spinning |

Three questions for every scene: **Could a real ant's body do this? Is there one little thing to love in it, and only one? Is it still clear as a
black shape?** The best moments of the termite films, by the user's own word, were this small: the step she started and took back, the feelers
waking first, the tiny rebound of a sinking chin, the second check of an egg, a feeler left lying over a sleeping friend.

Blind ants have no eyes to act with. **The feelers are the face:** forward and quick is curious, low and slow is tired, stopped dead is alarm, one on a
friend is love.

## The four batches

Three scenes each, 6 to 12 seconds. The little thing is what the scene is for.

| | Scene | What happens | The little thing |
|---|---|---|---|
| **1. On the road** | Always in a Hurry | Small, medium and soldier walk the same trail, each at her own pace | The little one passes under the soldier without slowing; the soldier's feeler dips to touch her |
| | On Guard | A soldier rears up at the trail's edge, jaws open, while workers pour past | One bumps her leg: she holds her pose, and only one feeler comes down to ask who it is |
| | Baby on Board | A worker straddles a grub and lifts; the back end drags; a sister takes it | The first two steps are out of time, the third together |
| **2. Growing up Button** | Hello | The egg opens, she wriggles out, a nurse finds her | She goes still the moment the feeler touches her |
| | Let Go! | Fed, she closes on the nurse's feeler and keeps it | The nurse stops pulling, waits, and it slides free |
| | Big Head | Pale and new, she stands; the head is heavier than she thought | Her chin touches the ground once; she widens her front feet and lifts it again |
| **3. Moving day** | Time to Go | One ant starts, touches two, they touch more, the pile comes apart into a line | The last sleeper is tapped twice |
| | Make Way for the Queen | The queen walks in the middle, small ones all round her | Her feeler rests on the worker in front the whole way |
| | Rest Stop | The column halts and closes over the brood | A grub's head shows between two workers; one shifts and covers it |
| **4. Home** | The Living Curtain | Ants hang from the roof holding each other's feet, breathing slowly | One lets go a foot, feels about for a better hold, finds it |
| | Egg Line | The queen lays; nurses take each egg and pass it on | A nurse checks the same egg twice |
| | Dinner's Here | Food comes in, and the grubs' heads come up one after another | Button already has hold of it |

Events are what normally happens, not lucky accidents. A scene may still change while it is made; its little thing is the last to go.

## One scene written out: On Guard, about 10 seconds

1. She stands at the edge, head low. Workers go by behind her. Feelers forward, moving separately.
2. Something in the ground: both feelers stop. *Half a second of nothing.*
3. Her front feet spread. The body tips up from the waist, the head follows a beat later, the jaws open last and stay open.
4. She holds. Not frozen: her back end breathes, one foot takes its weight again.
5. A small worker runs into her back leg. The pose does not move. One feeler comes down, touches the little one twice.
6. The worker is off already. The feeler goes back up, not quite as straight as before.

## Pieces first, scenes from the pieces

The user's rule from Termites 2.0: before making a new clip, see what code and the clips we have can do. So each batch leaves pieces the
game can use again, and the long scenes are put together from them.

- **All workers:** walk, hurry, stop, turn, stand, feel about, greet by touch, bump and go round, sleep, wake.
- **Load:** lift, walk with a load, lead a pair, follow in a pair, set down.
- **Soldier:** rear up, hold guard, ask with one feeler, come down, grip, let go.
- **Hanging:** take hold, hang, change a foot, drop. **Queen:** walk, halt, lay. **Grub:** rest, wriggle, beg, eat, hold on.

Small, medium and soldier share one 31-joint skeleton, so a piece is made once and then fitted: feet, pace, and the soldier's heavy head.
Every piece has its reason in the game (a touch, a smell, a load, an order to move), never a random roll.

## How each batch goes

1. **Watch the real ones** (video in the browser pane, muted) and write down two or three little things seen.
2. **Three to five key poses per scene as pictures**, and as black shapes. Mend them until they read.
3. **Animate:** body, then weight, then feet, then feelers last.
4. **One critic with fresh eyes** who sees only pictures, then the close look of the guide. No rivals and no crowd of critics for ordinary scenes. The
   guide's whole path only for the two big ones: Make Way for the Queen and The Living Curtain.
5. **The film goes into the chat early**, marked "not finished": normal speed, then slow. The user's word decides.
6. **Approved is locked.** The next batch starts after that.

## Steps

- [x] **0. The stage.** Copies of the chosen models in a folder of our own (Astra's originals are left as they are), a film tool that shows them from an ant's
  height and from a player's, and a bend test of every joint. Check the soldier's head on a small walk before anything else.
- [ ] **1. On the road.** Also decides the pace and the look of all that follows.
  Key poses shown to the user 22 December (`python tools/driver_ants_road.py OUT`); nothing moves yet.
- [ ] **2. Growing up Button.** Uses the egg, the three grubs, the pupae and the pale new adults Astra made; hatching and shedding were already tried
  out in Astra's viewers, so look at those first.
- [ ] **3. Moving day.**
- [ ] **4. Home.**
- [ ] **5. Into the game**, planned with the user then.

## The stage, and what building it showed

- `tools/driver_ants.py`: the models as actors for `tools/coat_film.py`, and the pose kit (body, head, jaws, feelers in plain words; a foot stays where it is
  told, whatever the body does). `bend` draws every joint both ways. `tools/driver_ants_road.py`: batch 1. Models: `Blockbench/Driver-ant-films/models`, copies.
- **A fault in two of Astra's files:** in `Soldiers-08/B-Round` and `Brood-05/Callow-Soldier` the last two cubes of the belly's tip (`gaster_back_22`, `_23`)
  hang on the right jaw, so they fly about when she opens it. Mended in our copy of the soldier; mend the callow the same way in batch 2.
- Astra's `leg_l`, `antenna_l`, `mandible_l` are on the ant's right side as she walks. The kit turns this round in one place (`SIDE`).
- Sizes used on the stage: soldier 1, medium 0.62, small 0.45 of their own models; the grub a worker carries is half of Button-Mature's. The grub's is a pick.
- Seen on film (a sleeve of ants along a branch, YouTube "Safari Ants create tunnel of live soldiers for workers"): the guards at the edge hardly move, the middle
  is a blur. So guards are still and workers never stop.
- From a standing player's height they are specks. Rearing up and the white grub show from there; a feeler does not, it is for a crouching player.

## The walk, and the ten essentials (agreed with the user, 22 December)

**First one walk, then ten sessions at once.** `tools/driver_ants_walk.py` is the walk all of them use; the ten start only when the user has said yes
to its film. The user pointed at the termite walk they made with Astra (`tools/termite_movement.py` on `codex/astra-colonies`) as solved, "especially for
blind ants". Kept from it: a foot that is down stays on its spot, slightly uneven steps, three feet always down, and a turn that runs through her:
feelers, head, body, belly. New for the ants (picks): 2.8 strides a second, a waist that bends in two places, a lower head, feelers that tap the
ground by turns, and slower in a hard bend (or the outer feet step past each other). `check` measures all of it. Speed in the game is not decided.

| | Animation | What is in it | The little thing |
|---|---|---|---|
| 1 | Everyone's walk | small, soldier; hurry, stop, turn on the spot | The soldier's heavy head arrives a beat late |
| 2 | Standing around | rest, feel about, clean a feeler | She checks the clean feeler, then does it once more |
| 3 | Hello, sister | two meet, touch feelers, go round each other | One turns back for a last touch |
| 4 | On guard | rear up, hold, come down | One feeler dips to ask who bumped her |
| 5 | Baby on board | lift a grub, carry alone or as a pair, set down | Two steps out of time, the third together |
| 6 | Feeding Button | beg, eat, hold on | The nurse stops pulling, waits, and it slides free |
| 7 | The queen | walk, halt, lay an egg, a nurse takes it | The nurse checks the egg twice |
| 8 | Digging | bite the soil, pull a crumb loose, carry it out | The crumb sticks to her jaw; she wipes it off |
| 9 | Bite and hold | lunge, grip, tug, let go | She braces her feet again but never opens her jaws |
| 10 | Hurt and falling | flinch, limp, die | A feeler is the last thing to go still |

Each session: its own files only, and three helpers who judge and never animate: one sees the key poses as black shapes, one sees only the film (cute or
cartoon?), one hunts faults (sliding feet, bodies in each other, stiff joints). All ten films go on the website. The living curtain, hatching,
sleeping and moving day come later. Ten copies need about 6 GB; the disk had 17 GB free, so look for old copies first.

## The website

Everything made so far can be seen on one page: https://claude.ai/artifact/8u7qU7Rdk9Zdn9ZmdjnpdP (private to the user until they share it).
Its files are in `Blockbench/Driver-ant-films/site/`. After a pose, clip or model changes, run `python tools/driver_ants_site.py` to pack
`ants.json` again, then update the page (index.html, ants.json and the three shedding films). The words are in index.html.

## To watch out for

- **They are tiny in the game**: the small worker 0.13 of a block, the soldier 0.38, the queen 1.4. Every film also gets one shot at that size
  from where a player stands. What cannot be seen there must be cheap, and must not be the point of the scene.
- **Blocks, not curves.** Corner squeezes and soil lips did not fit Minecraft in the termite films; use whole blocks, slabs and flat ground.
- **All real ants.** The user wants no crowd of thousands; 100 to 120 real ones is the October number. A scene has to work with the few that are there.
- **Not in this plan:** beetles, robber flies, snakes, the pangolin, the arch and the bridge of ants, anything done to the player.
- The brood needs a pupa stage and the colony needs to be able to move before batches 2 and 3 can play in the game. The films do not wait for that.
