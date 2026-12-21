# Round 21, reader 14: everything drawn and heard on the player's side

Files read whole unless a part is named.
**S/client:** SavannaClientEvents, SavannaMudClient, MudPlayerLayer, MudFootprints, MudFootprintParticle, BurrowBlocksClient, LushGrassClient, PlantWind, PlantPushClient, LilySway, BloodMistParticle, MopaneLeafParticle, RingParticle, KopjeAirParticle, SunbeamParticle, FallParticle, FlyBuzzSound, SwarmBuzzSound, InsectVoices, FlyCloudRenderer, FlySwarm, AcaciaLimbModel, AcaciaTrunkCutModel, BoulderModel, DoumModel, DustAtFootModel, GroundEdgeModel, StrawLandModel, TreeHoleModel, TrunkLook, SwimFold, StandTilt, BowDraw, CrocodileRollClient.
**Renderers (S/client):** Barb, Buffalo, BullShark, Bullfrog, Catfish, Cheetah, Cicada, Crab, Crocodile, DeathsHeadHawkMoth, Distichodus, Dragonfly, Gemsbok, GiantWaterBug, Hippo, HoneyBadger, HoneyBee, HoneyBeeQueen, Impala, KingBaboonSpider, LeopardTortoise, Lion, MartialEagle, MartialEagleChick, Monitor, Otter, Remains, RockPython, ScrubHare, SmallCreature, Snail, SpottedHyena, Tadpole, Tilapia, Tumbleweed, Vulture, Warthog.
**Models (S/client):** Buffalo, Cheetah, Crab, Crocodile, Gemsbok, Hippo, HoneyBadger, HoneyBee, Impala, LeopardTortoise, Lion, MartialEagle, MartialEagleChick, Monitor, Otter, RockPython, ScrubHare, SmallCreature, SpottedHyena, Vulture, Warthog.
**S/client/bee:** BeeBatch, BeeFaces, BeeWall, HiveWallModel, SwarmRenderer, WallCrawlers. **S/client/dust:** all 25 files.
**F/client:** BoneMesh, BoneMeshRenderer, BoneFrames, SoftMesh, FaceLayer, MudCoatLayer, MudCoatLook, YoungPaleLayer, StingPainOverlay, RailedBody, DraggedTail, PoseMemory, ClientEvents, FrameWatch, ReportShot.
**In part, to settle doubts:** `savanna/animal/FlyCloudEntity` (whole), `BullSharkEntity`, `RemainsEntity`, `BullfrogEntity`, `SpiderDen`, the "in sight" boxes of every animal; `savanna/block/PlantPush`, `SwayingPlant`, `ReedBlock`; `savanna/weather/DustDevilEntity`; `framework/animal/HitChain`; `SavannaEntities`; the animation files (which bones each clip moves), the model files' sizes and the two player mud pictures; Minecraft's `SoundEngine`, `PlayerRenderer`, `EntityRenderer`, `ParticleEngine`; GeckoLib 4.9.3's `GeoRenderer` and `GeoEntityRenderer`.
**Older notes:** `docs/OPEN-BUGS.md` (the drawing entries), rounds 4, 12 (headings), 19 and 20 (drawing).

### 1 (C, proven): singing insects fall silent and stay silent after the Ambient slider has been at 0 for a while
**In play:** the player turns "Ambient/Environment" all the way down, plays on, and later turns it up again. The cicadas and crickets that were singing the whole time stay silent (up to three of each kind) until each stops its song or the player walks more than 31 blocks away; while they are "in the list" no other insect of that kind may take their place either, so the savanna is mute round him. The same with a dust devil and the Weather slider, but one lives only 16 to 24 seconds.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/InsectVoices.java:59`, `:65`, `:111`; `client/dust/DustDevils.java:51` (its sound is started once, when it is first met).
**Proof:** Minecraft, with a slider at 0, drops the sound's channel but leaves it in its two other lists (`SoundEngine.java:326-328`: only `instanceToChannel` is cleaned), so `isActive` (`:400-407`) stays true for ever and the sound's `tick` still runs. `InsectVoices` line 59 drops a voice only if it `isStopped` or not `isActive`: neither happens. Line 65 then refuses that insect a new voice and counts it to the three.
**Tried to refute:** this is R19-4, which was fixed for the grove's voices, the falls, the flies and the swarms (each now ends itself while muted: `GroveVoices.muted`, `FlyBuzzSound.muted`). `InsectVoices` was left out. Turning the slider down and up inside one pause menu is harmless; it needs one tick of play at 0.
**Fix:** the same line as the others: in `onTick` start none, and in `Voice.tick` stop, while the Ambient slider is 0. No change to play otherwise.

### 2 (C, proven): far from the world's middle the cave light beams tremble as one walks
**In play:** past some hundred thousand blocks from the middle, the light shafts in caves and their pools of light on the floor jitter in small steps against the rock while the player moves (steps of 0.8 cm at 100,000 blocks, 3 cm at 500,000, 6 cm at 1,000,000). The dust motes in the same beam stand steady.
**Where:** `client/dust/CaveBeamVolume.java:145-155` (the shape is kept as `float` world places), `client/dust/CaveSunbeams.java:245`, `:456-463`, `:486-502`.
**Proof:** a `float` has 24 bits, so near 100,000 it can only hold steps of 1/128 block, and both the beam's corners and the eye (`(float) eye.x`, line 245) are rounded to that before they are taken from each other. The eye's rounding jumps as the player walks, and the whole beam with it.
**Tried to refute:** every other drawing in the dust folder, the bees and the falls takes the eye away in `double` first (motes: line 350). BUGS 611 was this same fault for the bees.
**Fix:** keep the arrays as places from the beam's own middle (small numbers) and take the eye from that middle in `double` once a beam.

### 3 (C, proven): mud never shows on the outer layer of a player's skin
**In play:** a player whose skin has a painted outer layer (jacket, sleeves, trouser legs, as most downloaded skins do) wades through mud and looks clean, or muddy only where the outer layer has holes, both to others and on his own arm in first person.
**Where:** `savanna/src/main/resources/assets/antcolonies/textures/entity/player_mud_full.png` and `player_mud_low.png`; drawn by `client/MudPlayerLayer.java` and `client/SavannaMudClient.java` (`onRenderArm`, only `rightArm`/`leftArm`).
**Proof:** I measured the pictures: the inner arm, body and leg areas are about 63% painted; the areas of the hat, jacket, both sleeves and both trouser legs are 0 pixels, all of them, in both pictures. The outer layer stands a quarter pixel off the body, so it covers the mud beneath.
**Tried to refute:** the third-person layer draws the whole player model with the mask, outer parts included, but those parts of the mask are empty. In first person the outer sleeve is drawn by Minecraft (`PlayerRenderer.java:217`) and the mask goes only on the inner arm.
**Fix:** copy each mask area onto its outer area in the two pictures, and draw the mask on the sleeve too in `onRenderArm`. The mud would then sit on the outer layer; where a skin has no outer layer it would be drawn a quarter pixel off the body, which can hardly be seen.

### 4 (B, proven): a bull shark vanishes at the screen's edge while up to half of it is still in view
**In play:** the player watches a shark pass and turns the camera, or stands on a bank with the shark's middle just off the side of the screen: its whole head or tail, 1.4 to 2.4 blocks of it, still well in view, pops out of sight, and pops back when its middle comes back. The bigger the shark the more.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/BullSharkEntity.java` (no `getBoundingBoxForCulling`; only `shouldRenderAtSqrDistance` at `:770`; its hit chain at `:198`); its box `registry/SavannaEntities.java:201` (1.2 wide).
**Proof:** Minecraft draws an animal only if its culling box, half a block wider all round, is in sight (`EntityRenderer.shouldRender`), and that box is the walking box unless the animal says otherwise. The shark's reaches 1.1 blocks from its middle; I measured its model at 2.75 blocks each way at size 1 (5.5 long; the biggest are 7.5, so 3.75 against 1.3). It happens every time its middle leaves the picture sideways.
**Tried to refute:** this is R4-23, fixed for the crocodile, the monitor and the otter with `HitChain.cullingBox`; the python, lion, buffalo and hippo have it too. The shark was left out though it has a hit chain. Nothing sets `noCulling`, and the chain's own parts are never drawn. Next worst is the boar warthog, 0.4 block short, hardly to be seen.
**Fix:** the same one line as the others: `getBoundingBoxForCulling` returns `chain.cullingBox(...)`. No change to play.

### 5 (C, proven): the mud on an invisible animal stays in sight
**In play:** a muddy buffalo, hippo, warthog, crocodile, monitor, otter, bullfrog or crab hit by a splash potion of invisibility goes, but its coat of mud is still drawn, an empty muddy shell walking about.
**Where:** `framework/src/main/java/com/antcolonies/client/MudCoatLayer.java:33-60`; `MudCoatLook.shows` asks only for mud and distance.
**Proof:** GeckoLib runs the extra layers for an invisible animal as for any other (`GeoRenderer.defaultRender` in 4.9.3 calls `applyRenderLayers` with no question asked); it hides the body only by giving it no way to be drawn. The mud layer brings its own.
**Tried to refute:** the player's own mud does ask (`MudPlayerLayer.java:34`), so it is an oversight, not a wish. Rare: the player must throw the potion.
**Fix:** `if (animatable.isInvisible()) return;` at the top of `render`. No change to play.

### 6 (C, proven): a buffalo calf, a lion cub and an otter pup stand in a grown animal's shadow
**In play:** a new calf, 0.4 of a bull's size, stands in the middle of a round shadow two blocks wide, more than twice its share; a cub has the grown lion's shadow (1.6 blocks wide under a body 0.6 wide), an otter pup the grown otter's.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/client/BuffaloRenderer.java:18`, `LionRenderer.java:15`, `OtterRenderer.java:60`: a fixed shadow, and no `getShadowRadius` of their own.
**Proof:** Minecraft's own animal renderers make the shadow follow the size (`LivingEntityRenderer.java:282`), but GeckoLib's renderer is not one of them: it takes the plain fixed number (`EntityRenderer.java:216`; GeckoLib 4.9.3's `GeoEntityRenderer` has no shadow code). That is why eighteen of the mod's renderers multiply by the size themselves. The calf starts at 0.4 of a bull (`animal_life/buffalo.json`), the pup at 0.55 (`otter.json`), and all lions share one renderer. Always so, for every young one within 16 blocks with shadows on.
**Tried to refute:** the shared `BoneMeshRenderer` does nothing about it. The same three renderers scale the body itself, so the body is right. Hippo, monitor, cheetah and vulture have the same fixed shadow, but no small young, so it cannot be seen there.
**Fix:** the same small method as the hyena's (`SpottedHyenaRenderer.java:23`); for the cub also its own smaller number. No change to play.

## Sound
- **Threads:** the block models drawn on chunk workers (limbs, trunk cuts, boulders, ground edges, dust at the foot, straw land, tree holes, hive walls) read only the land they are handed; their stores are bounded and safe for many threads, and those that hold pictures are emptied when resources are reloaded.
- **F3+T:** the bees' ready poses, the bone shapes, the dust pictures and the body plans are all made anew (the fixes R19-2, R19-7, R20-58 are right and whole).
- **Changing world:** dust, beams, falls, devils, footprints, groves and swarms forget the old world. Nothing here keeps growing: every list has a cap or is cleared.
- **Sounds:** the groves, falls, flies and swarms stop at 0 on their slider and start again after (R19-4, R19-5); only the insects were left out (finding 1).
- **Far from the middle:** everything but the cave beams takes the eye away in exact numbers first.
- **In sight:** the crocodile, monitor, otter, python, hippo, buffalo, lion, cheetah, hyena, vulture, eagle, fly cloud and carcasses have boxes that cover what is drawn; only the shark is left (finding 4).
- **Animals of one kind sharing bones:** every place that turns a bone by hand cleans up after itself, or each clip sets that bone anyway (checked by reading the clip files for the otter's jaw, the python's root and eyes, the bullfrog's head). A carcass mirrored onto its other side is not drawn inside out.
- **Held things** (fish, hare, prey, the spider's soil ball) are drawn once, at the jaws; what a crocodile holds is turned and its frame put back every time (R4-24, R4-26).
- **See-through drawing:** each of the mod's own drawings puts the depth, blending and culling switches back.
- **Unloaded land:** none of the client's searches loads a chunk.

## Not reached
- `BodyLanguage`, `BodyRecorder`, `InsectModel`, `LoadLooks`, `CarriedLoadLayer`, `ClampedHeadLayer`, `LostLegRenderer` and the `Ant*` renderers (framework): only insects of the colonies use them, so left out.
- Costs per frame were judged by reading only, nothing measured. Shader packs and Sodium-like mods: only by reasoning.
- Nothing was seen in the game.
