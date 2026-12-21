Round 19, reader 1: the dust, sunbeams, falls and airs the player's own machine draws (every file of `client/dust` and eight files of `client`; listed at the end). Read only, nothing run. D = `savanna/src/main/java/com/antcolonies/savanna/client/dust`, MC = the unpacked `net/minecraft`.

### 1 (B, proven): the wind of the rocky steppe is heard deep underground
**In play:** in a mine or cave anywhere under the rocky steppe, however deep, the open wind blows round both ears, in gusts, as if one stood on top.
**Where:** `D/SteppeAir.java:120`, `D/KopjeAir.java:44-46`, `D/GroveVoices.java:64`, `D/GroveAir.java:204-207`
**Proof:** `SteppeAir.tick` tries columns within 28 blocks sideways and sets `met = 100` for any whose top block is the steppe's (line 120), before any height is looked at (`off` with the eye's height comes only at 124, for the particles). `LevelSteppe.at` always reads from the column's top down. So `near()` stays true at y = -50 and `KopjeAir.open()` gives 1. `GroveVoices.tick` hands that to `WIND.open(gust, 1)`, which makes the air at least 0.23 * 0.8 * (0.25 to 1) whatever the depth; the `Around` sound is relative with no attenuation. The mopanes' wind has no such fault: it goes by `crown.far(eye)`, height counted. The plan (`rocky-steppe.md`, step 6, "The sounds") calls it "the wind in the open"; nothing there means it for caves.
**Fix:** in `KopjeAir`, let `open()` fall with how far the eye lies under the surface at its own column (heightmap; 1 at the top, 0 some 8 to 10 blocks under). Changes only the sound under ground.

### 2 (B, proven): after a resource reload, falling leaves, falls' foam and spray, shimmer, ripples and midges come back thin or not at all
**In play:** change a resource pack, the language or the mipmap level (or press F3+T) while in a mopane grove or by a big fall: from then on fewer leaves fall or less foam stands, less again after each reload, until the world is left and entered again (or another dimension).
**Where:** `D/ThornveldAir.java:49,52,60`, `D/Falls.java:90-91,135`, `D/KopjeAir.java:52-54,62-65`
**Proof:** each keeps its own list of the particles it let go, drops from it only those with `!isAlive()`, and takes the list's size as "so many are up". On a reload `ParticleEngine.reload` calls `clearParticles()` (`MC/client/particle/ParticleEngine.java:296, 620-625`), which empties the engine's maps without calling `remove()` on any particle. Those are never ticked again, so they stay "alive" in the mod's lists for good and use up the limits: 120 leaves (`GroveAir.java:90`), 1500 for the falls (`FallsAir.java:117`), 60 / 24 / 60 on the steppe. The lists are cleared only when the level changes (`DustClouds.java:76-85`). The reload is reached from `VideoSettingsScreen.java:132`, `LanguageSelectScreen.java:66`, `Options.java:814`, `KeyboardHandler.java:249`. How much is lost depends on how many were up: a few in a thin grove, most of the limit by a great fall.
**Fix:** clear these lists on a resource reload (a small client reload listener calling one `forget()` in the three classes). No change to looks.

### 3 (C, proven): with the Ambient/Environment slider at 0 for a while, wind and falls stay silent after it is turned up again
**In play:** play a little with Ambient at 0, turn it up beside a waterfall or in a grove: no sound until one has gone out of its hearing and come back.
**Where:** `D/GroveVoices.java:105-108`, used at `GroveVoices.java:65,68,71` and `D/Falls.java:94,97,100,106`
**Proof:** when a source's volume is 0, `SoundEngine.tickNonPaused` takes the sound out of `instanceToChannel` but leaves its `soundDeleteTime` entry (the branch `if (f2 <= 0.0F)`). `isActive` answers true for any sound whose `soundDeleteTime` has passed (put at `tickCount + 20` in `play`), so for this one always. `lost()` asks `isActive`, hence never says lost; the sound has no channel but goes on ticking with its volume up, so `isStopped()` is false too. No new one is started until the wanted loudness falls to 0 and the old one stops itself. (All sound off by the Master slider is handled: there `play` never registers it.)
**Fix:** remember in the voices that the source's volume was 0 (`options.getSoundSourceVolume(AMBIENT) <= 0`): stop them and drop the fields then, so they start anew. Nothing else changes.

### 4 (C, proven): the last world is kept in memory on the title screen
**In play:** nothing seen; after leaving a world its client-side chunks stay in memory until another world is entered (matters only with little memory).
**Where:** `D/CaveSunbeams.java:62,92-95`, `D/LevelCaveWorld.java:37`, `D/ThornveldAir.java:19,27-33` (`LevelCanopy.java:42`), `D/KopjeAir.java:23,32-37` (`LevelSteppe.java:51`)
**Proof:** the three static readers hold the `Level` given in `begin`. `DustClouds.onTick` clears everything when the level becomes null, but `CaveSunbeams.clear`, `ThornveldAir.clear` and `KopjeAir.clear` do not let go of it; only `LevelDustGround.clear` does (`level = null`). The old `ClientLevel` with its chunk cache is therefore still reachable. It is one world at most, replaced at the next `begin`, so it does not grow.
**Fix:** `begin(null)` on the three readers in those `clear()` methods. No change in play.

### 5 (C, proven): cave light shafts and the rainbow shine through Blindness, Darkness and thick fog
**In play:** with the Blindness or Darkness effect (or a very short view distance) everything goes black, but light shafts up to 44 blocks off and the falls' rainbow (up to 80) still glow in the black.
**Where:** `D/CaveSunbeams.java:306-312,358-365`, `D/Falls.java:174-180`
**Proof:** both draw with `getPositionColorShader` (the motes with `getPositionTexColorShader`). The game's own `position_color.fsh` (read from the 1.21.1 client jar) only multiplies the colour: no fog in it. They are added onto the picture (`SRC_ALPHA, ONE`), so nothing dims them. The blowing dust in the same event uses `getRendertypeTranslucentShader`, which knows the fog.
**Fix:** draw neither while the camera's entity has Blindness or Darkness, or fade them by `RenderSystem.getShaderFogEnd()`. In clear air nothing changes.

## Checked and sound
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

## Files read in full
`client/dust`: BlowingDust, CaveBeamVolume, CaveSunbeams, DustBits, DustClouds, DustDevil, DustDevilSound, DustDevils, DustGround, DustScreen, FallBow, Falls, FallsAir, GroveAir, GroveVoices, KopjeAir, LeafFall, LevelCanopy, LevelCaveWorld, LevelDustGround, LevelFalls, LevelSteppe, SteppeAir, Sunbeam, ThornveldAir. `client`: SunbeamParticle, KopjeAirParticle, MopaneLeafParticle, RingParticle, DustAtFootModel, PlantWind, LushGrassClient, TumbleweedRenderer. In part: DustDevilEntity, TumbleweedEntity, DevilWind, LilySway; Minecraft's ParticleEngine, SoundEngine, Minecraft, LevelRenderer.
