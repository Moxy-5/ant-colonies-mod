# The honey bees in the game: what is ready, what is decided (started 2026-12-07)

For the session that puts Neon's East African honey bee into the game (Neon's phase 4, Claude's lane). This is not the
whole plan yet: the hives' life (the brain, the stages, the swarm, the badger, the smoke) is to be planned with the user
first, as a colony insect (strict realism). This page holds what already exists so that session does not start from
nothing, and what the user has already decided.

## Read first

- Neon's card `docs/handoff/east_african_honey_bee.md` and its plan `docs/plans/east-african-honey-bees.md`, both on
  `neon/studio` (not merged yet: merge `neon/studio` first; the three bee files already here, the worker's model, its
  texture and `beehive/curtain_slots.json`, came from it and will merge clean if Neon has not changed them).
- `docs/research/bee-cost.md`: what the card's drawing methods cost, measured in the game, and what each way of saving
  does to the look.

## Ready in the code (`savanna/.../client/bee/`, built 2026-12-07, checked by `BeeFacesTest` and the bench)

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

## Not decided (the user's call when the hives are planned; `docs/research/bee-cost.md`, "What the picks do to the look")

- **A calm hive's moving wall bees** (the card: 15 in 100 of the wall): they cost 0.35 ms a frame a hive with every
  face. Without them a calm wall is a still carpet close up. A middle way that cannot be seen: only on hives within
  about 16 blocks.
- **The real "hero" bees' cap:** the card has 4 to 8 a hive. Five hives together are then 20 to 40 real mobs, the
  biggest cost left (worked out at 1.4 to 3 ms a frame and 1.0 ms a tick, not measured: no bee mob exists yet). A cap
  for the whole apiary shows as fewer real bees a hive.
- **Wall bees stamped without legs and bellies:** not taken (the wall's edge bees are seen from the side). `BeeWall`
  stamps every face.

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

## Measured

See `docs/research/bee-cost.md` ("The game's own way, measured") for the numbers of `BeeBatch` against every face.
