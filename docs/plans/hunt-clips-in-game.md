# The new animations into the game

22 December 2026, the user: "were ready to start putting them in game lets plan it out", with helpers to speed it up. The clips and their
branches: `docs/plans/hunt-animations.md`. Every number is Claude's pick. **Steps 1 to 3 are
built and on `master` since the same day**; as built: `docs/plans/cheetah.md`, `spotted-hyena.md`, `lioness-hunts.md`. What follows is the plan as it was; step 4 is open.

## What the code already has, and what it lacks

- **Two animals in one scene** already play in the game (`Duets`; cheetah and impala, eagle and hare). `CheetahHunt.strike` and its handing over to
  the body are the pattern to copy. The lion, impala and warthog are already duet players; **the hyena is not**.
- **The cheetah** already lies down after a kill, eats and sits on lookouts; it only shows the wrong clips (`drink`, `rest`, `sit`).
- **Lions hunt only buffalo.** `LionHunt` is written round the buffalo from end to end (herd, holds, spots). Do not stretch it: the impala's catch
  is a small hunt of its own beside it.
- **Hyenas hunt nothing.** And they live only on the deadwood flats, where there are no impala: `run_bite`, made on an impala, has no place yet.
- **A scene of four** (the pack on the gemsbok) is new: `Duets` knows two partners.

## Step 1: the approved clips onto `master` (one pair of hands)

Merge the hyena's and the cheetah's branches, and the lioness's at `084dfd212` (the impala's catch finished; the warthog is still being made).
They fit but for `duets/cheetah.json`: write it again with `python tools/duets.py write`. Checks: `duets.py --check`, `body_plan.py check`, build. Measure the
game's start once before and after: the cheetah's clip file grew from 4.6 to 8.4 MB. The gemsbok's branch waits for the user's yes.

## Step 2: three builders at the same time

Each in its own copy and branch off step 1, each touching only its own files. Merged one after the other, then tested together.

**A. The cheetah** (`CheetahEntity`, `CheetahGoals`, `CheetahHunt`). Easy: right clip, right moment.
- The meal: `eat_down`, `eat`, `eat_up`, lying at the place its plan gives; bites come off at the clip's own bite times.
- `pant` after a kill and after a failed sprint; `pant_stand` where it cannot lie down. `lookout` once in a long enough sit.
- `docs/plans/cheetah.md` says when and where for each. Tests: `cheetah`; one new, a meal eaten to its end after a save and load.

**B. The hyenas' tug of war** (`SpottedHyenaEntity`, `SpottedHyenaGoals`, its renderer). Middling.
- The reason: two grown ones eat at one body and its **leg bone comes off** (`RemainsEntity` already has that moment). They carry it a few blocks to open flat
  ground (the scene needs a clear circle of 4 blocks) and fight over it. No room, or danger near: one just crunches it, as today. The bigger or older one wins.
- New: the hyena as a duet player, and the leg of meat drawn in the scene with its own clip. A fright cuts it: both let go.
- Tests: `hyena`; two new, the scene plays to its end and the leg is gone once; cut in the middle, neither is left stuck.

**C. The lioness and the impala** (a new `LionAmbush`, small hooks in `LionGoals` and `ImpalaEntity`). The hardest of the three.
- The reason: a hungry grown lioness, no buffalo herd in reach, an impala herd of at least 6 grown ones near (the cheetah's own floor, so the two
  hunters together cannot eat a herd up). Alone or with sisters lying back; at dusk and dawn like the pride's hunt.
- She creeps up unseen to about 5 blocks from one that stands with its head turned away, and freezes; the scene is laid where the impala stands. It needs
  a flat open circle of 5.6 blocks: she picks a prey that stands on such ground, and if it is seen or walks on, the herd bolts and she has lost.
- After it: the body stays in `dead_limp` and becomes the carcass; the pride eats it. That needs feeding spots measured on the impala's body.
- Tests: `lion`; two new, the hunt from stalk to body away from any player; interrupted in the middle, both are free again.

## Step 3: join, test, play

Merge A, B, C; build; the categories `cheetah`, `hyena`, `lion`, `impala` together. Then the user plays it: what to summon is in the report.

## Step 4: the next scenes, when their films are approved

- **The warthog**: C's code with another prey, once the lioness's session shows its film.
- **The hyena pack and the gemsbok**: hyenas learn to hunt (by night, three or more, a lone or straggling gemsbok, a herd floor), and `Duets` learns more
  than two partners. `run_bite` becomes the snap in the chase. The biggest piece; its own plan.
- The cheetah's `sit` made again from the lookout's proper sitting pose; its `rest` with the tail on the ground.
- One film tool and one pose kit out of the four sessions' own.

## Decided by the user, 22 December

- Hyenas stay on the deadwood flats, and some impala live there too, fewer than on the drylands. Counted in the tests: 11 herd places in
  2213 chunks of flats, against 35 in 2577 chunks of the rest of the savanna.
