# The honey bees in the game: the plan in stages (started 2026-12-07, staged 2026-12-08)

For putting Neon's East African honey bee and its hives into the game (Neon's phase 4, Claude's lane). The user,
2026-12-08: "lets get started on adding the bees to the game ... check the neons handoff and fables work on the bees
... lets plan it out first in stages before we start"; tests on **4 servers** (`tools/run_game_tests.sh 4`).

## Read first

- Neon's card `docs/handoff/east_african_honey_bee.md` and its plan `docs/plans/east-african-honey-bees.md`, both on
  `neon/studio` (not merged). **Take the bee files file by file** (`git checkout neon/studio -- <files>`), not the whole
  branch: `neon/studio` also holds the honey badger's first stage, the rhinoceros beetle and a remade sun beetle, none of
  them in this plan. The bee files touch nothing else (checked 2026-12-08): the clip file, the drone's and queen's
  models and pictures, the body plan, 3 block states, 50 block models, 3 item models, 15 block pictures, and Neon's four
  makers in `tools/` (`honey_bee_models.py`, `honey_bee_anims.py`, `beehive_models.py`, `beehive_export.py`). The three
  files already here (the worker's model and picture, `beehive/curtain_slots.json`) are the same as Neon's.
- Fable's work (2026-12-07, `claude/bee-cost`, in this line): `docs/research/bee-cost.md` (what the card's drawing
  costs, measured) and the drawing code below ("Ready in the code").

## How real (my reading of the user's own words; say if it is wrong)

Fable's first page said "a colony insect (strict realism)". The user's own words say otherwise twice: the living things
list (2026-11-16) has the honey bee "fun first, not a colony insect", and to Neon (2026-12-06) "realistic as
inspiration, not all in on realism, and really good in Minecraft". CLAUDE.md's rule keeps strict realism for the ants
and termites. So the bees are **fun first, inspired by the real bee**: real behaviours used where they make the game
better, numbers picked for play, no source checking. They do not use the framework's colony brain (that is for ants and
termites and far heavier than a hive needs); a hive is a small record of numbers (stage 2).

The real bee the game borrows from (*Apis mellifera scutellata*, well known): small colonies that swarm many times a
year and leave a home readily (absconding) when food runs out or they are disturbed; nests in tree hollows (baobabs
above all), termite mounds and the ground, and in the open under branches more often than European bees; famously
defensive, many guards out at once and a chase of hundreds of metres; smoke hides their alarm smell so they calm;
no flying at night or in rain; water carried home and wings fanned at the entrance to cool the comb; the death's head
hawkmoth walks in at night smelling like a bee and drinks honey; the greater honeyguide leads honey hunters to hives.

## The plan in stages

Each stage ends with something to see in the game, its tests in a new category `bees` (my pick, so runs stay short),
and a full run at stages 3 and 6 and before any merge into `master` (4 servers). Every new clip use is checked offline
and filmed frame by frame (CLAUDE.md's rule); the cameras are read through before each first film.

### Stage 1: the hives as blocks (nothing alive yet)

- Neon's bee files taken (above); `ModelFilesTest` and `body_plan.py check` read them as the game will (Neon's exports
  stopped the mod loading twice before, BUGS 531 and 562).
- The three hive blocks: `hanging_beehive` (facing, upper and lower half, `stage_0` to `stage_7`, `raided`,
  `abandoned`), `cavity_beehive_acacia` and `cavity_beehive_baobab` (the same and `opened`), with Neon's models.
- **The bee wall baked into the block's picture** (`BeeWall.quads`, a model that adds the wall to Neon's comb), lit
  from the cell it hangs in (the bench's bees came out black), made when a chunk asks and only a few kept (a mature wall
  is 6.6 MB). A wall state on the block (`full`, `thinned`, `parted`) so the later stages swap it once, not bee by bee.
- `/antcolonies hive <hanging|acacia|baobab> <stage> [facing] [opened]` puts one where you look; a hanging hive only
  under a limb whose wood reaches the block's underside (Neon's collar meets it flush; a gap would show).
- Checked by eye in a film beside Neon's viewer: each stage from below and the side, the facing against `quarterTurns`,
  the cavity's bark beside the new acacias' and the baobab's own bark. **The wings shown both ways** (hard-edged
  cut-out, or see-through in the chunk's sorted layer): the user picks by eye.
- Measured: a frame with five mature hives in view; a hive's chunk part redrawn (Fable: 8.65 ms off the main thread).

### Stage 1, as built (2026-12-08, `claude/bees-blocks`)

- **Neon's files taken file by file** from `neon/studio` (87: the hive and bee models, state files, pictures, the slot
  file, the bee's clips and body plan, Neon's makers in `tools/`, the card and the brief). `body_plan.py check` now
  takes a family plan's two-bone legs (Neon's own rule for the bee, taken with it).
- **The blocks** (`block/hive/`, signed up in `registry/HiveBlocks`): `HiveBlock` (facing, half, the wall state),
  `HangingHiveBlock` (all ten stages; one block for `stage_0` to `stage_2`, two from `stage_3`), `CavityHiveBlock`
  (`stage_1`, `stage_3`, `stage_5` to `stage_7`, `raided`, `abandoned`, and `opened`; always two blocks), `HiveStage`,
  `HiveWall` (`full`, `thinned`, `parted`). The outline is read from Neon's model boxes as the state file turns them
  (`HiveModels`, the one reader of the state files). The two halves go together: break one and the other goes.
- **Where a comb hangs (my pick):** only under a block whose solid box reaches its underside at the middle (a log, a
  bottom slab, a fence, rock); never under leaves, air, a top slab or another hive. Take the wood away and the comb
  falls (it breaks; no drops yet, stage 5 brings honey and wax). The hanging hive's item puts a mature `stage_6`
  (`stage_2`, one block, where there is no room below); the hollows' items put a closed `stage_6` in two blocks.
- **The wall of bees baked into the block's picture** (`client/bee/HiveWallModel`, wrapping Neon's models): each block
  draws the bees whose slots lie in it, turned with its model (checked against Minecraft's own turn in
  `HiveModelsTest`), lit from its own cell (`noOcclusion`, so not black). Made when a chunk asks; the last 24 walls
  kept. `thinned` is the wall after its bees took off (`BeeWall.afterLaunch`), `parted` the smoked wall
  (`BeeWall.smoked`). A hollow shows its 12 guards on the apron closed, 122 bees opened (mature).
- **A hollow wears its trunk's bark (my pick, from the first film):** Neon's acacia bark was warmer and yellower than
  the new acacias' and showed as a patch, so the hollow's bark faces take the picture of the trunk block above or
  below it (umbrella thorn, camel thorn, baobab, any bark age); standing alone it keeps Neon's bark.
- **The commands:** `/antcolonies hive hanging <stage> [facing] [full|thinned|parted]` under the block looked at;
  `/antcolonies hive acacia|baobab <stage> [closed|opened] [facing] [wall]` in place of the block looked at and the one
  under it (the wings' look switch of the first build, `/antcolonies hive wings`, is gone with the user's pick).
- **Tests:** `HiveModelsTest` (every state has its one line in the state file, every model and picture there, the
  hanging hive's lower block from `stage_3` in the state file and the slot file alike, each block draws its share of
  the wall once, the wall and outline turn as Minecraft turns the comb); game tests `HiveTests` in the new category
  `bees` (four: hangs from wood and falls with it, only under wood that reaches the underside, the two halves go
  together, the command hangs one under the block looked at).
- **Filmed** (`tools/film/hive_look.film`, 36 hives: every hanging stage, the four facings, the three walls, the
  hollows open and closed in umbrella thorn, camel thorn and baobab; every shot both wing looks): the bees sit on the
  comb at every stage and facing, lit as the comb is. **Measured:** with up to about 20 hives in view the middle frame
  took 0.66 ms (1 frame in 20 over 1.28 ms): the baked walls cost nothing a frame, as Fable measured.
- **The wings see-through (the user's pick by eye, 2026-12-08: "See-through"):** in the chunk's sorted layer, a golden
  cluster with misty wings (hard-edged they showed as a silvery pattern of wing edges). The only look now; the switch
  and `HiveLooks` are out. It sorts about 900 wing faces a mature hive when the chunk is drawn; filmed again with no
  switch, the middle frame 0.73 ms.
- **Not done here:** Fable's "stamp only the faces that show" for the wall bees, and the redraw time of a hive's chunk
  part, are measured when the hive book starts changing walls (stage 2).

### Stage 2: the hive's life as numbers (the hive book)

- One saved record a hive (the tree book's way, `Forest`): its place and kind, stage, bees, honey, brood, wax, mood,
  its flower spots and its last visit. Worked on every few seconds while its chunk is loaded; caught up by sums when the
  player comes back, nothing at all while away.
- **Food from the real flowers:** the hive reads the open flowers and flowering bushes within its reach from their
  own `nectar` (Neon's woodland plants, the lilies, the raisin bush, the lotus, the horned melon), refreshed once a day.
  Balance (from the woodland's counts): within 32 blocks a woodland hive has about 14 open flowers and 3 bushes in
  flower, within 64 about 55. **My pick: a 48-block reach**, so a hive in the woodland is fed and one on bare grass is
  hungry; the numbers fixed against the counts here.
- **Growing:** a fed hive climbs a stage every 1 to 2 days (my pick: founding swarm to mature in about 10 to 14 game
  days, far faster than real, so the player sees it); a hungry one stops, then shrinks, then leaves (absconding, stage 6).
- The season from the shared source only (`Seasons.now`; today always the rains, so nothing waits); the dry season's
  leaving and swarming waits there for the seasons.
- `/antcolonies hive info` and a day skip for tests; the block's stage follows the numbers.

### Stage 3: the real bees (the "hero" bees)

- `honey_bee` as a real mob on the small creatures' kit (`SmallCreature`, as the sun beetle), Neon's 12 clips, the
  stinger and pollen baskets shown only when the card says, see-through wings.
- **Flight:** the sun beetle's `BeetleFlight` (a planned line up, level and down) made shared for any small flier if it
  fits the bee, never a copy (two fails on it and it is rethought).
- **What they do, each for a real reason:** by day and dry weather only, 4 to 8 a hive by its size, spawned at the
  hive within 32 blocks of a player and gone past it: guards at the entrance (`entrance_fan` when hot), foragers flying
  to the open flowers the hive knows (landing on Neon's flower perches, `flower_forage`, a sip taking the flower's
  nectar down), water carriers at the nearest water on hot days, foragers home with pollen showing and a few dancing
  on the comb (`waggle_dance`) when they found rich flowers. A couple of drones at a mature hive in the afternoon.
- **The cap** (my pick, Fable's third): at most 10 real bees for all hives within 32 blocks of a player together, so a
  wild hive is never short (wild hives stand far apart) and a crowd of hives never multiplies the cost.
- Its own spawn rule: only from a hive, never the world's spawner (so not in a spawning group; written in
  `docs/LIVING-THINGS.md`).
- Measured: the real bee's cost a frame and a tick (Fable worked it out at 35 to 75 microseconds; now measured).

### Stage 4: the hive defends

- **The moving wall bees** (the shimmer, Fable's open call; my pick, the way Fable found cannot be seen): drawn by
  `BeeBatch` only on hives within about 16 blocks, so a calm wall close up is never a still carpet.
- **What angers it** (my picks): hitting or breaking the hive, a shot into it, an explosion near it, or a player
  standing within 3 blocks of the comb unsmoked. First the warning: the curtain ripples, 20 or so guards buzz the
  intruder for about 5 seconds; leave and it calms. Animals do not anger it yet (the honey badger later).
- **The eruption:** the wall thins (one swap to `thinned`) and about 100 to 120 bees pour off in one swarm (one
  `AngryBeeSwarm` entity on the server, drawn by `BeeBatch`, one buzz sound), the hollow round the player's face so it
  never blinds; 4 to 6 real guards land on the player and sting (`cling_sting`, the hit at tick 9) or dive (`dive_sting`,
  tick 10).
- **The chase:** 40 to 60 blocks from home; diving into water ends it (the swarm hovers over the water, then goes
  home); home again, the bees re-settle and the wall fills (`full`).
- **Stings** (my pick, tuned in play): half a heart and a little poison a sting, so a whole swarm is dangerous to a
  player without armour but outrun to water or 60 blocks away.
- Measured: an angry hive beside four calm ones (Fable: about 0.3 to 0.7 ms a frame for the swarm).

### Stage 5: smoke and the harvest

- **Smoke calms:** a lit campfire under the hive (Minecraft's own rule for its bees, so players know it) parts the
  curtain (the `parted` wall, a third of the bees kept, Neon's `smoked_keep_ratio`), the combs show, no eruption.
- **Taking honey:** a cut takes comb from the hive's honey: Minecraft's own honeycomb, and honey bottles with an empty
  bottle (my pick: no new items, so candles, honey blocks and every recipe players know work). Without smoke, an
  eruption. A hive cut too often goes hungry and in the end leaves (stage 6).
- **The cavity opened:** breaking into a cavity hive's bark (`opened`) shows the combs and the queen on Neon's queen
  perch (the queen as a real mob, `honey_bee_queen`).
- An abandoned hive gives wax only and is safe.

### Stage 6: swarming and leaving

- **Swarming:** a full, fed hive in the rains grows queen cups (`stage_7`); then half its bees fly out with the old
  queen as a swarm cloud (`BeeBatch`, a few real bees in it), cluster on a nearby limb (a new hive block at `stage_0`,
  Neon's bivouac), and after a day or so fly 40 to 120 blocks to a new home: a free limb or hollow. The old hive drops
  back a few stages with a new queen.
- **Leaving (absconding):** starving, a fire near the hive, cut or broken into too often: every bee goes as a swarm, the
  comb is left `abandoned` (and later the dry season, through the shared season source).
- Tests: a soak of a few hives over many game days (the numbers hold, swarms find homes, nothing grows without end).

### Stage 7: wild hives in new land

- New land lays hives: hanging under the new acacias' and the figs' limbs, cavities in baobabs (their living hollow)
  and in old acacias, mostly in the woodland near flowers (my pick, fixed against the counts: about one hive every
  150 to 200 blocks of woodland, so two hives' chases never overlap).
- The spawning check list in CLAUDE.md where it applies (the hives are laid with the land and kept for good; the real
  bees come only from them); the quiet-savanna gate kept (`BigSavanna.livesInLand`).
- Measured: new land as fast as before; a frame and a tick near a wild hive; the balance against the flowers written
  down.

### Later, not in this plan (each needs its own animal or the user's yes)

- The honey badger raiding a hive (the `raided` stage is ready; Neon has only the badger's first stage).
- The death's head hawkmoth walking in at night (its plan's steps 4 to 6, `docs/plans/lilies-and-moth.md`).
- The greater honeyguide leading the player or the badger to a hive (really known with people; the badger tie is a
  story nobody has proved, fine fun first).
- **Keeping bees** (my pick: later, not now): East Africans hang log hives in trees and wait for a swarm to move in;
  the player could do the same and keep hives at home. Neon's card planned for 4 to 5 kept hives; the cap in stage 3
  already keeps that cheap.
- Bees nesting in dead termite mounds (real and common, a nice tie to the mod's own mounds; needs a model from Neon).
- Bee-eaters, dragonflies, mantises and chameleons eating the real bees.

## Ready in the code (`savanna/.../client/bee/`, built 2026-12-07 by Fable, checked by `BeeFacesTest` and the bench)

| Class | What it does | Use it for |
|---|---|---|
| `BeeFaces` | Neon's worker as ready-made faces in blocks at the card's scale, in three lots: body, legs (thickest first), wings. Ready poses: `rest()` (wings folded), `wingsUp()` and `wingsDown()` (the two flying poses the card asks for), `farLook()`. `of(model, pose)` makes any other pose. Remade when resources reload. | Everything that draws a bee that is not a real mob. |
| `BeeWall` | Reads the slot file (`slots("hanging" or "cavity", stage)`), the card's rules (`launched`, `afterLaunch`, `smoked`), a bee's place on a slot (`cling(slot, quarterTurns)`), and the whole wall as block faces (`quads(slots, quarterTurns, sprite)`). | The hive block's model: hand `quads` out in the cut-out layer with no side, as the bench's `WallModel` does. The chunk then holds the wall and it costs nothing a frame. |
| `BeeBatch` | The moving bees in one go a frame: `begin(camera, projection, screenHeight)`, `add(place, faces, light, wingTint)` for each bee, `end(buffers)`. Leaves out faces turned away, legs under a pixel wide, bees off the screen. | The angry swarm, the wall's moving bees, far bees. Call it from `RenderLevelStageEvent`, stage `AFTER_ENTITIES`, as the bench does. |

Also ready: the bee's picture is in the block atlas (`assets/minecraft/atlases/blocks.json`), which a bee in a chunk's
picture needs. The bench (`client/bench/BeeBench`, off unless `-PbeeBench`) shows all three used together and measures
them: `./gradlew runFilm -PbeeBench -PfilmScene=tools/film/bee_cost.film`.

## Decided by the user

- **2026-12-07, "that sounds perfect ... just build it":** the moving bees are drawn without the faces turned away and
  without legs that are under a pixel wide on the screen (by the picture's own lens and height, so a spyglass still
  shows them). Built into `BeeBatch`. Claude's addition of the same kind, for the user to say no to: bees off the
  screen are not written at all.

## Fable's open calls, now picked (2026-12-08; `docs/research/bee-cost.md`, "What the picks do to the look")

- **A calm hive's moving wall bees** (the card: 15 in 100 of the wall; 0.35 ms a frame a hive): **my pick, drawn only
  on hives within about 16 blocks** (stage 4), the middle way Fable found cannot be seen.
- **The real bees' cap:** **my pick, 10 for all hives within 32 blocks of a player together** (stage 3). Wild hives
  stand far apart, so a hive keeps its 4 to 8; only a crowd of hives (kept bees, later) shares them, guards first when
  angry.
- **Wall bees stamped without legs and bellies:** not taken (the wall's edge bees are seen from the side). `BeeWall`
  stamps every face; stamping only the faces that can never be seen (against the comb) is measured in stage 1.

## What the hive's code must look after (found by building the bench)

- **Light:** baked bees take their light from the hive block's own cell. On a full solid cube they come out black (the
  bench's bee nest), so the hive block must let light in (Neon's models are not full cubes; check `noOcclusion` and the
  block's light).
- **Wings in a chunk:** cut-out (hard edges, as `BeeWall` is used today) or the chunk's see-through layer, which
  Minecraft sorts again as the player moves. Show the user both.
- **A bee is either in the wall or in the batch, never both:** a wall bee that starts moving (the shimmer, the swarm
  leaving) must come out of the block's faces, which means the block's state changes and its chunk part is drawn again
  (8.65 ms off the main thread for a mature wall, a frame or two late). Plan the states so that happens a few times,
  not bee by bee.
- **A change of state is one swap:** a stage growing, smoked, the badger's gash, the wall thinning. Bees drawn by the
  batch can bridge it (fly off, walk up) so it does not pop.
- **Memory:** a mature wall's face list is about 6.6 MB. Make a wall when a chunk asks and keep only a few, never one
  for every stage, facing and state at once.
- **The hive's facing:** `quarterTurns` turns the slots about the block's middle; which facing is which turn is not
  checked against Neon's block states yet.
- **The flying pose:** `wingsUp()` and `wingsDown()` swing the wings only; the legs hang as the model stands. Neon's
  `cruise_fly` tucks them: bake the two flying poses from that clip's pose with `BeeFaces.of(model, pose)`.
- **The far look** (the card: past 24 blocks) is hardly needed now: past about 13 blocks a batch bee already has no
  legs and no faces turned away. Measure before adding it.
- **The slot file's own numbers** (`curtain_shingle_pitch_rad`, `smoked_keep_ratio`) are read from the file; the scale
  0.142 is `BeeFaces.SCALE`.
- **Spawning:** the hero bees and any hive laid by new land go through the spawning check list in `CLAUDE.md`.
- **A hive's chunk part is redrawn whenever anything in its 16-block cube changes** (a door, a crop, a torch), not only
  the hive: keep the wall's faces as few as the look allows (Fable's note in `docs/research/bee-cost.md`).

## Measured

See `docs/research/bee-cost.md` ("The game's own way, measured") for the numbers of `BeeBatch` against every face.
