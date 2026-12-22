# Round 19: what the player's own machine draws and plays (reading round, 2026-12-21)

**What was read:** the dust, the falling leaves, the falls' foam, spray and rainbow, the cave light, the wind and water
sounds; the trees' and grass's sway, the ground's edges, the model code, the fitting of bodies to the ground. The animals'
own drawing classes were read with their animals in rounds 14 to 16.

**No grade A finding:** no crash, and nothing a frame has to pay for that grows with time.

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

8 findings: 0 A, 3 B, 5 C. The readers' own files: `round-19-readers/`.

## Grade B

### R19-1 (B, proven): the wind of the rocky steppe is heard deep underground

**Status (2026-12-21): fixed (fa4c932c0; heard in the game only): the steppe's wind dies down with the daylight that reaches a cave.**

**In play (2026-12-21):** B. in a mine or cave anywhere under the rocky steppe, however deep, the open wind blows round both ears, in gusts, as if one stood on top.

**Where:** `D/SteppeAir.java:120`, `D/KopjeAir.java:44-46`, `D/GroveVoices.java:64`, `D/GroveAir.java:204-207`

**Proof:** `SteppeAir.tick` tries columns within 28 blocks sideways and sets `met = 100` for any whose top block is the steppe's (line 120), before any height is looked at (`off` with the eye's height comes only at 124, for the particles). `LevelSteppe.at` always reads from the column's top down. So `near()` stays true at y = -50 and `KopjeAir.open()` gives 1. `GroveVoices.tick` hands that to `WIND.open(gust, 1)`, which makes the air at least 0.23 * 0.8 * (0.25 to 1) whatever the depth; the `Around` sound is relative with no attenuation. The mopanes' wind has no such fault: it goes by `crown.far(eye)`, height counted. The plan (`rocky-steppe.md`, step 6, "The sounds") calls it "the wind in the open"; nothing there means it for caves.

**Fix:** in `KopjeAir`, let `open()` fall with how far the eye lies under the surface at its own column (heightmap; 1 at the top, 0 some 8 to 10 blocks under). Changes only the sound under ground.

### R19-2 (B, proven): after a resource reload, falling leaves, falls' foam and spray, shimmer, ripples and midges come back thin or not at all

**Status (2026-12-21): fixed (fa4c932c0; seen in the game only): a resource reload empties the airs' lists too.**

**In play (2026-12-21):** B. change a resource pack, the language or the mipmap level (or press F3+T) while in a mopane grove or by a big fall: from then on fewer leaves fall or less foam stands, less again after each reload, until the world is left and entered again (or another dimension).

**Where:** `D/ThornveldAir.java:49,52,60`, `D/Falls.java:90-91,135`, `D/KopjeAir.java:52-54,62-65`

**Proof:** each keeps its own list of the particles it let go, drops from it only those with `!isAlive()`, and takes the list's size as "so many are up". On a reload `ParticleEngine.reload` calls `clearParticles()` (`MC/client/particle/ParticleEngine.java:296, 620-625`), which empties the engine's maps without calling `remove()` on any particle. Those are never ticked again, so they stay "alive" in the mod's lists for good and use up the limits: 120 leaves (`GroveAir.java:90`), 1500 for the falls (`FallsAir.java:117`), 60 / 24 / 60 on the steppe. The lists are cleared only when the level changes (`DustClouds.java:76-85`). The reload is reached from `VideoSettingsScreen.java:132`, `LanguageSelectScreen.java:66`, `Options.java:814`, `KeyboardHandler.java:249`. How much is lost depends on how many were up: a few in a thin grove, most of the limit by a great fall.

**Fix:** clear these lists on a resource reload (a small client reload listener calling one `forget()` in the three classes). No change to looks.

### R19-3 (B, proven): the lump in a feeding rock python is wide but never tall

**Status (2026-12-21): fixed (b8905daa7; seen in the game only): the rail's pressing goes on top of the clip's own height.**

**In play (2026-12-21):** B. while a python swallows a young warthog, and as it lies on full afterwards, its body swells out sideways only; from the side the lump hardly shows. Neon's clip makes it up to 1.56 times (piglet) and 1.88 times (teen) as high.

**Where:** `framework/src/main/java/com/antcolonies/client/RailedBody.java:126-131`, `:163`, `:201`

**Proof:** GeckoLib 4.9.3's `GeoModel.handleAnimations` runs `tickAnimation` (writes the clip's scale into the bones), then `setCustomAnimations`. `RockPythonModel.setCustomAnimations:100` always calls `body`, which calls `BODY.pose` (:131). During a duet and in `FULL_PIGLET` / `FULL_TEEN`, `RockPythonEntity.railed()` (:783-793) is false, so the weight goes to 0; `pose` then sets the height scale of all 29 body bones to 1 (:128) and leaves the width alone. In `african_rock_python.animation.json`, `body_1` peaks at [1.66, 1.56, 1] in `hunt_piglet_swallow` and [2.079, 1.88, 1] in `hunt_teen_swallow`: drawn as 1.66 by 1 and 2.08 by 1. `docs/plans/python-hunt.md:158` knows the rail fights a girth scale, but says the swollen middle does show after the meal. The sleep clips' breathing (1.5% in height) is lost the same way.

**Fix:** with no weight, return without touching the scale; with weight, multiply the clip's height scale by the pressing (`bone.getScaleY() * (1 + w * (flat - 1))`) at :163 and :201. The reset is not needed: `tickAnimation` writes every bone's scale again for each animal drawn (from its clip, or from its own snapshot). Changes the look only: the swallow as Neon made it.

## Grade C

### R19-4 (C, proven): with the Ambient/Environment slider at 0 for a while, wind and falls stay silent after it is turned up again

**Status (2026-12-21): fixed (631d79b30): they come back.**

**In play (2026-12-21):** C. play a little with Ambient at 0, turn it up beside a waterfall or in a grove: no sound until one has gone out of its hearing and come back.

**Where:** `D/GroveVoices.java:105-108`, used at `GroveVoices.java:65,68,71` and `D/Falls.java:94,97,100,106`

**Proof:** when a source's volume is 0, `SoundEngine.tickNonPaused` takes the sound out of `instanceToChannel` but leaves its `soundDeleteTime` entry (the branch `if (f2 <= 0.0F)`). `isActive` answers true for any sound whose `soundDeleteTime` has passed (put at `tickCount + 20` in `play`), so for this one always. `lost()` asks `isActive`, hence never says lost; the sound has no channel but goes on ticking with its volume up, so `isStopped()` is false too. No new one is started until the wanted loudness falls to 0 and the old one stops itself. (All sound off by the Master slider is handled: there `play` never registers it.)

**Fix:** remember in the voices that the source's volume was 0 (`options.getSoundSourceVolume(AMBIENT) <= 0`): stop them and drop the fields then, so they start anew. Nothing else changes.

### R19-5 (C, proven): the last world is kept in memory on the title screen

**Status (2026-12-21): fixed (631d79b30): it is let go.**

**In play (2026-12-21):** C. nothing seen; after leaving a world its client-side chunks stay in memory until another world is entered (matters only with little memory).

**Where:** `D/CaveSunbeams.java:62,92-95`, `D/LevelCaveWorld.java:37`, `D/ThornveldAir.java:19,27-33` (`LevelCanopy.java:42`), `D/KopjeAir.java:23,32-37` (`LevelSteppe.java:51`)

**Proof:** the three static readers hold the `Level` given in `begin`. `DustClouds.onTick` clears everything when the level becomes null, but `CaveSunbeams.clear`, `ThornveldAir.clear` and `KopjeAir.clear` do not let go of it; only `LevelDustGround.clear` does (`level = null`). The old `ClientLevel` with its chunk cache is therefore still reachable. It is one world at most, replaced at the next `begin`, so it does not grow.

**Fix:** `begin(null)` on the three readers in those `clear()` methods. No change in play.

### R19-6 (C, proven): cave light shafts and the rainbow shine through Blindness, Darkness and thick fog

**Status (2026-12-21): half fixed (631d79b30): not drawn under Blindness or Darkness. Left: with a very short view they still shine through the fog.**

**In play (2026-12-21):** C. with the Blindness or Darkness effect (or a very short view distance) everything goes black, but light shafts up to 44 blocks off and the falls' rainbow (up to 80) still glow in the black.

**Where:** `D/CaveSunbeams.java:306-312,358-365`, `D/Falls.java:174-180`

**Proof:** both draw with `getPositionColorShader` (the motes with `getPositionTexColorShader`). The game's own `position_color.fsh` (read from the 1.21.1 client jar) only multiplies the colour: no fog in it. They are added onto the picture (`SRC_ALPHA, ONE`), so nothing dims them. The blowing dust in the same event uses `getRendertypeTranslucentShader`, which knows the fog.

**Fix:** draw neither while the camera's entity has Blindness or Darkness, or fade them by `RenderSystem.getShaderFogEnd()`. In clear air nothing changes.

### R19-7 (C, likely): after changing resource packs in a world, some ragged ground edges can keep wrong pictures

**Status (2026-12-21): fixed (631d79b30): the pictures are cleared again once the new ones are loaded.**

**In play (2026-12-21):** C. after a resource pack change (or F3+T) that moves the block pictures about, some earth edges may show bits of other blocks, till the next reload. Needs chunks being built during the reload, so mostly while land is still loading or on a server (single player is paused meanwhile).

**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/GroundEdgeModel.java:65`, `:121`, `:142-145`, `:179`; the same pattern in `client/DustAtFootModel.java:54`, `:104`, `:173`

**Proof:** `MADE` is static, keyed only by the packed surroundings, and cleared in `ModifyBakingResult`. That event fires in the background (`ModelManager.loadModels:225`), before the new block sheet is uploaded in `apply` (:250), which waits for the other loaders (:129). A chunk built in between by the old models fills the just-emptied map with pictures at their old places, and nothing clears it again. (`TreeHoleModel`'s map is safe: its key holds the bark picture itself, a new object after a reload.)

**Fix:** clear the map in `ModelEvent.BakingCompleted` too (fired inside `apply`, after the upload, :256). No change to play.
**Note:** `LilySway`'s recorded plants also keep old picture places over a reload, but are recorded again within 100 ticks: leave it.

### R19-8 (C, proven path, rare): the two halves of a tree hole can wear different bark

**Status (2026-12-21): open: left alone: not worth what it would cost, as the finding says.**

**In play (2026-12-21):** C. when a trunk turns dead or burnt, one hole in sixteen (its halves in two chunk sections) can keep the old bark on its lower half until something near it changes.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/TreeHoleModel.java:50`, `savanna/.../tree/TreeHoles.java:108-116`

**Proof:** both halves read the trunk block over the upper half, so the lower half reads two blocks up. A block change redraws only sections within one block (`LevelRenderer.setBlocksDirty:2517-2525`). With the upper half at y = 16k, the trunk read is at 16k + 1: its change redraws y 16k to 16k + 2, not the lower half's section. If the trunk beside or under the lower half changes in the same moment or later, that section is redrawn after all, which hides it most of the time.

**Fix:** probably none worth its cost; if wanted, when a trunk block changes on the client over a hole, mark the lower half's section too. No change to play.

## Found sound (no finding)

From `1-dust-air.md`:

- **Level null, left or changed:** `DustClouds.onTick` clears all when the level is another; `onRender` and `tumbleweed` return on a mismatch. Minecraft stops every sound on a level change (`Minecraft.updateScreenAndTick`), so no dust devil, wind or fall is heard in the next world. A tumbleweed's and a dust devil's calls come from the client's side only.
- **No voices piling up with Ambient at 0:** looked for and not so (see 3: `isActive` stays true, so no new one is made every 40 ticks).
- **Unloaded land:** every reader asks `getChunk(x, z, false)` and takes null; the few `level.getBlockState` beside a column give void air on the client, nothing is loaded.
- **Limits:** 2000 bits of dust, 16 funnels, 24 cave beams, 1500 of the falls, 120 leaves, 60 / 24 / 60 on the steppe; streamers die within 3 seconds. The flood fill for a skylight stops past 48 columns, all marches and loops end.
- **Array bounds in the draw order:** bits and funnels fit `ORDER` (2000 + 16) and the 16 bits of the index.
- **Buffers, textures, shaders:** none kept: Minecraft's shared `Tesselator`, sprites asked each frame, so a reload moves nothing wrongly. An empty mesh is null and handled.
- **Render state:** depth mask, cull, blend and light layer are put back in all four draws and in `DustScreen` (shader colour too); in Fabulous graphics the event fires while the particles' own target is bound, so the dust goes there as particles do.
- **Division by zero, NaN:** the guards hold (`steps >= 1`, `rings >= 2`, `dist + 0.01`, `sum > 0`, columns not known are left out).
- **Settings:** Particles Decreased and Minimal thin or stop all of it but the funnel of a dust devil, which is meant (`DustDevils`, class comment).
- **Player null, spectator, flying:** checked before the dust devil's tug; feet skip spectators, riders and the invisible.
- **Threads:** only `DustAtFootModel` runs off the main thread; it reads the region it is given and its cache is a concurrent map, cleared at each bake.
- **Falls:** one chunk a tick, sections without falling water passed by their palette.
- `SunbeamParticle` and `SteppeAir`'s list of beams are no longer drawn by anything (`CaveSunbeams` took over); harmless.

From `2-sways-models.md`:

- LilySway: the set of hidden plants is safe across the chunk builder's threads; it and the live plants are emptied on a change of world, and a plant whose block or land goes is let go. Live plants are capped at 48 flowers and 500 tufts. No map is changed while walked. No division by zero (`swaySpread` is never under 0.25, the bend's height never under 0.25, the dust devil's bend guards its middle). The light cache is cleared and its batches are ended every frame. A plant is drawn 20 ticks longer after it goes back, so it does not blink out.
- FallParticle: placed and sized in its constructor, so its first frame is right; no picture set gives no particle; reads of unloaded land give air; no divisor can be 0.
- GroundEdgeModel, StrawLandModel: read only the chunk builder's own copy of the land, one block away, which a block change does redraw. The packed edges fit their 32 bits. The earths' models are all cutout, as the edge pictures need.
- BoulderModel: its made faces belong to the model, so a reload starts clean; works with no block state (as an item).
- Block colours (burrow lip, lush grass, mud): all handle a missing world or place.
- BowDraw, ScrubHareModel, ScrubHareRenderer: missing bones are handled; the first frame before a tick is handled (`Attention.aim`); a carried hare is left to the eagle's renderer.
- MartialEagleChickModel, MartialEagleChickRenderer: the change from hatchling to brancher takes model, coat and clips together, and the size is set afresh for each chick drawn. Nothing found.
- SoftMesh: used only by the honey badger, whose clips scale no bone, so its division by the joint's scale is safe; the turn's axis is guarded near zero; the shared scratch arrays grow as needed and are used on the drawing thread only; meshes are dropped when the body plans are read again.
- RailedBody, apart from finding 1: pieces of no length and straight up or down are handled; the joints array is the right length.
- TrueFloors: a route reads Minecraft's own region, so it never loads land; the extra cost is one block and its shape a square looked at; its copy of Minecraft's square reading matches 1.21.1; doors as Minecraft's.
- Dedicated server: every event class in the two `client` packages is signed up for the client only. Outside them, `MudCoat` keeps its client half in a class of its own, `OwnBones.model` touches the client only when drawing, `Reports` asks first which side it is on; the buzz sounds are plugged in from the client set-up.

Files read in full: LilySway, FallParticle, GroundEdgeModel, BoulderModel, StrawLandModel, TreeHoleModel, BowDraw, ScrubHareModel, ScrubHareRenderer, MartialEagleChickModel, MartialEagleChickRenderer, SoftMesh, RailedBody, TrueFloors; also SwayingPlant, PlantPush, PlantWind, TrunkLook, BoulderBlock, FallsAir, RockPythonModel, SavannaClientEvents, Attention. In part: BoneMesh, PlantPushClient, RockPythonEntity, SavannaMudClient, GroundBlocks, LilyShape, DustDevil.
