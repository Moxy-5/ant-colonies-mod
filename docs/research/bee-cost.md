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
about 0.45 ms more. **Read "What the picks do to the look" below before taking any of them: two can be seen, and two
lines above were too hopeful.**

## What the picks do to the look (2026-12-07, the user: "be completely honest ... will any of your changes affect how they look")

None of the picks is built; nothing in the game has changed. They were judged here against Neon's model, by sums, not
by eye: the bench's pictures are gone (a later film cleared the folder), its wall bees were black (the bench's own
light fault), and Neon's hive viewer is not in the repository, so what the wall bees did in the view the user approved
is not known to Claude.

The model's numbers that decide it (one model pixel is 0.0089 blocks): the bee is 0.23 blocks long; its body stands
**0.05 blocks off the comb on legs 0.06 long and 0.008 to 0.013 wide, straight down under the body**. At Minecraft's
normal view on a 1080p screen a leg is a pixel wide at about 6 to 10 blocks (1440p: 8 to 13; a spyglass: ten times as
far), a whole bee 22 pixels long at 8 blocks and 7 at 24.

| Pick | Seen? | Where |
|---|---|---|
| 1. Calm wall wholly baked | **Yes, close up** | Every calm hive (stages 0 to 7, raided) within about 16 blocks: the wall is a still carpet, no wing flick, nothing shifting; the only life the real bees at the entrance and the flowers. Worst at stage 0 (a bare cluster of 95 bees, nothing else to look at) and at night or in rain (no real bees out, so nothing moves at all). Past about 16 blocks nobody can tell. |
| 2a. Fliers without the faces turned away | **No** | A box's back is always behind its own front; the thin cards (wings, antennae, fur) keep both sides. |
| 2b. Fliers without legs "past a few blocks" | **Yes as written**, no if done by size on screen | Legs are a pixel wide only past 6 to 10 blocks, not "a few". Dropped only where a leg is under a pixel on the screen (so a spyglass still shows them) it cannot be seen. |
| 3. Hero cap for the whole apiary | **Yes, at an apiary** | One hive, or wild hives over 32 blocks apart: no change. Five hives together: about 2 real bees a hive where the card has 4 to 8, so fewer at the entrances and on the flowers. An angry hive must take its 4 to 6 guards first, or fewer bees land on the player or the badger. |
| 4. Wall bees with only the faces seen | **Yes at the hive's outline** if legs and bellies go | A hanging hive is looked at from below and its wall curves, so the bees at the outline, the bottom rim, stage 0's cluster, stage 7's beard, the raided gash's edge and the opened cavity's combs are seen from the side: without legs their bodies float 0.05 blocks off the comb, without bellies they are open shells. Safe only for faces inside the bee (where two of its boxes touch), a far smaller saving, not counted yet. This pick never changed the frame rate, only background work and memory. |

**Two lines above that were too hopeful:** "flying legs are tucked and a pixel wide" holds only past 6 to 10 blocks;
and "120 fliers about 0.45 ms" holds only for a swarm watched from that far (on a badger). A swarm on the player is
within a few blocks, keeps its legs, and costs about **0.7 ms** (measured, faces turned away left out).

**With only what cannot be seen** (2a, 2b by size on screen, the inside faces of 4, moving wall bees only on hives
within about 16 blocks): one hive about 0.55 to 0.85 ms a frame; five calm hives close together about 2.6 to 4.2
(the moving wall bees' part worked out at 0.6 to 0.7 of the measured 1.74). The card's five-hive target cannot be met
without a change that shows close up at a five-hive apiary; 60 frames a second on this PC holds either way.

## The game's own way, measured (2026-12-07, the user: "that sounds perfect ... just build it")

Built as the game's own code (`savanna/.../client/bee/BeeBatch`, with `BeeFaces` and `BeeWall`; the plan
`docs/plans/honey-bees-game.md`): no faces turned away, no legs under a pixel wide on the screen, and (Claude's
addition, the same kind) no bees off the screen. The bench filmed again with both ways side by side (frame times over
the empty field's 0.38 ms; this run a little slower than the first, another game was running):

| What | Every face | The game's way |
|---|---|---|
| 5 calm hives' 175 moving wall bees, 8 blocks off | +2.16 ms a frame | **+1.05** |
| 120 fliers 2 to 8 blocks off (the pass, beside 4 calm hives) | 1.01 | **0.33** |
| All 5 hives angry (600 fliers) | +7.61 | **+3.85** |
| 120 fliers 15 to 21 blocks off (a swarm on a badger) | +1.55 | **+0.64** |
| 120 fliers round the camera (a swarm on the player) | +1.55 | **+0.26** |
| 120 fliers in the card's far look, for comparison | +0.51 | |

- **The film's picture is 540 pixels high**, so there the legs went at 3 to 6 blocks; on a 1080p screen they stay to 6
  to 12. The two near rows (the wall bees, the fliers 2 to 8 blocks off) will cost about a fifth to a third more on a
  1080p screen (worked out from the face counts). The far swarm (no legs on either screen) and the swarm round the
  camera (every leg on either screen) hold as measured.
- **A swarm on the player is the cheapest case, not the dearest:** most of it is behind or beside the camera.
- **The card's far look is hardly worth adding now:** 0.51 against 0.64 for the whole bee without what cannot be seen.
- Not looked at by eye: another session's film cleared the pictures before they were opened. What stands in for it:
  `BeeFacesTest` (the whole bee is there in its three lots; a leg is only ever left out where it is under a pixel; no
  bee in the picture is ever left out, at four lenses and three screen shapes), and the faces-turned-away rule is the
  bench's own from the first film, whose picture was looked at. The hive session's first film is the eye's check.

**Looks that come from baking the wall itself (the card's own design, with or without the picks):** a baked bee cannot
move at all; its wings are hard-edged unless they go to the sorted see-through layer; it is lit as a block, a real or
moving bee as a mob, so the two kinds side by side may differ a little in shade (not seen yet with right light); and a
change of state (a stage growing, smoked, the badger's gash, the wall thinning as the swarm leaves) is one swap, a pop,
unless moving bees are drawn to bridge it.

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
