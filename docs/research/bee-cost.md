# What Neon's honey bees will cost in the game (measured 2026-12-07)

The user: "look at neons work on the bees in the handoff and calculate and measure how much it will cost in game with
all of the added optimizations". Neon's card is `docs/handoff/east_african_honey_bee.md` and its plan
`docs/plans/east-african-honey-bees.md`, both on `neon/studio` (not merged). Nothing of the bees' game code exists yet
(Neon's phase 4, Claude's), so this measures the **drawing methods the card orders**, with Neon's real worker model,
in the real game, and works the rest out from numbers the project has already measured.

## How it was measured

A bench, off unless asked for (`savanna/.../client/bench/BeeBench.java`, `./gradlew runFilm -PbeeBench
-PfilmScene=tools/film/bee_cost.film`; the frame limit off, view distance 12, this PC):

- **The resting wall in the chunk's own picture:** every `minecraft:bee_nest` gets the bees of a hanging hive stamped
  on it at the card's slots (`beehive/curtain_slots.json`) as plain block faces. 230 bees for the mature hive.
- **The moving bees in one batched pass a frame:** drawn round armor stands from ready-made faces (two wing poses), as
  the card says: all faces, with the faces turned away left out, and the card's far look.
- Frame times from the film's own meter (`FilmFrameMeter`), the pass's own time from the bench.

Taken from `neon/studio` for it: the worker's model and texture and the slot file (nothing else of the bees).

## What Neon's files hold (counted)

| | |
|---|---|
| A calm worker (stinger and pollen hidden) | 26 boxes, 156 faces: 7 body boxes, 12 leg boxes, 7 thin cards (wings, antennae, fur) |
| Wall bees a hanging hive | 95 (founding) to 230 (mature) to 265 (swarming) |
| A mature hive's wall | 35,880 faces; five hives 179,400 |
| The hive's own comb models | at most 102 boxes, 612 faces a hive: nothing |

## Measured

| What | Result |
|---|---|
| Empty field | 0.36 ms a frame to draw |
| 1 mature wall in the chunk (35,880 faces) | 0.36 ms: **no cost a frame**, as the card says |
| 5 mature walls in the chunk (179,400 faces) | 0.36 ms to draw; the whole frame 0.35 ms longer (the graphics card) |
| Working one mature hive's faces out when its chunk part is drawn again | **8.65 ms** on a chunk-building thread, **4.4 MB** sent to the graphics card |
| The 5 hives' chunk part drawn again twice a second | one frame of 6 to 10 ms each time (0.4 otherwise) |
| The moving bees' pass | **60 nanoseconds a face written**: 9.4 microseconds a whole bee |
| 5 calm hives, each with 15% of its wall drawn moving (175 bees) | **+1.95 ms a frame** (the pass 1.74) |
| 1 angry hive (120 flying) beside 4 calm ones | **+2.9 ms a frame** (the pass 2.64; the 120 fliers alone 1.13) |
| The same, faces turned away left out | +2.45 ms (the pass 2.20) |
| All 5 hives angry (600 flying) | **+6.0 ms a frame**; faces turned away left out +4.4 |
| 120 flying in the far look (10 boxes) | 0.41 ms |

## Worked out, not measured

- **The real "hero" bees** (4 to 8 a hive, GeckoLib mobs): no bee mob exists to measure, and a stand-in scene of 40 sun
  beetles failed twice (taken out). From the project's measures (a termite 92 microseconds a frame, a Matabele 116 with
  227 boxes, most of it the animation and bones, not the boxes): **35 to 75 microseconds a bee**, so 8 heroes about
  0.3 to 0.6 ms a frame, 40 (five hives) 1.4 to 3 ms. On the server a small insect is 0.025 ms a tick (measured,
  `stressFortyInsects`): 8 heroes 0.2 ms a tick, 40 about 1.0.
- **The hive's brain** (numbers once a second): the far termite colonies' brains cost 0.004 to 0.008 ms a tick each;
  the card's 0.01 is fair.

## Against the card's targets

The card: a bustling hive at about 0.2 ms a tick and 0.5 ms a frame, and 4 to 5 kept hives under a tenth of a termite
mound. A termite mound near the player is about 2.2 ms a tick (measured) and about 3.5 to 4.6 ms a frame (50 termites
at 70 to 92 microseconds).

| | Server, ms a tick | Client, ms a frame | Verdict |
|---|---|---|---|
| 1 calm hive | 0.2 | 0.35 moving wall bees + 0.3 to 0.6 heroes = 0.65 to 0.95 | server meets the target; client about 1.5 times over |
| 5 calm hives | 1.0 | 1.95 + 1.4 to 3 = 3.3 to 5 | **about one whole termite mound, not a tenth** |
| 5 hives, one angry | 1.0 | 2.9 + heroes = 4.3 to 6 | fits 60 frames a second (16.7 ms) on this PC, a third of the frame |
| 5 hives, all angry | 1.0 | 6.0 + heroes = 7.4 to 9 | half the frame |

So: **the baked wall is truly free a frame; the moving bees and the heroes are not, and they are multiplied by the
number of hives.** It runs at 60 frames a second on this PC, but it is not "zero lag" and misses the card's own
five-hive target by about ten times.

## What gets it to the target (my picks, by the measured rates)

1. **A calm wall wholly baked, no moving wall bees** (the shimmer only while a hive is warning). Saves 0.35 ms a hive:
   five calm hives' wall cost goes to nothing.
2. **Flying bees without legs past a few blocks and without the faces turned away** (the fly cloud's rule; flying legs
   are tucked and a pixel wide): 120 fliers about 0.45 ms where they cost 1.13; the far look 0.41 (measured).
3. **The hero cap for the whole apiary, not each hive** (8 to 10 within 32 blocks in all): 0.3 to 0.75 ms a frame and
   0.25 ms a tick however many hives stand together.
4. **Wall bees stamped with only the faces that can be seen** (no comb-side faces, no legs under the body: 49 to 70 of
   156): a hive's redraw 2.7 to 3.9 ms and 1.4 to 2 MB where it is 8.65 ms and 4.4 MB.

With these, five calm hives come to about 0.4 to 0.75 ms a frame and 0.25 ms a tick (the card's target), an angry hive
about 0.45 ms more.

## Things the card does not say, found by building it (for phase 4)

- **A hive's chunk part is redrawn whenever any block or light in its 16-block cube changes** (a door, a crop growing, a
  furnace, a torch), not only when the hive changes: five untrimmed hives in one cube are 43 ms of a background thread
  and 22 MB each time. Not a stall (Minecraft does it off the main thread by default), but pick 4 matters.
- **The card's far look past 24 blocks cannot apply to the baked wall** (a chunk's picture does not change with
  distance); it does not need to, the wall is free.
- **The wings:** the card wants them see-through; in a chunk they are either cut-out (hard edges, as the bench drew
  them) or go to the chunk's see-through layer, which Minecraft sorts again as the player moves. The user's eye decides.
- **Light:** the bench's wall bees came out black: baked bees take their light from the hive block's own cell, so the
  hive block must not be a full solid cube (Neon's is not) or its bees must be lit from the cell they hang in.
- **The bee texture must be stitched into the block atlas** (`assets/minecraft/atlases/blocks.json`; done on the bench's
  branch).
- **Memory:** a mature wall kept ready is about 6.6 MB of Java memory; one kept for every stage, facing and state
  (calm, smoked, angry) would be hundreds of MB. Make them when a chunk asks and keep only a few.
- **Not known:** slower PCs and graphics cards (this one draws the empty field in 0.36 ms); Sodium and shaders; the
  real hero bee's cost (worked out above, to be measured with its first mob).
