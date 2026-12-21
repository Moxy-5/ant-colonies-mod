Read: the small insects (dragonfly, cicada, field cricket, armored ground cricket, rhinoceros beetle, sun beetle, shield bug, locust), what they share, how they come and go, and their voices. Paths below: `A/` = `savanna/src/main/java/com/antcolonies/savanna/animal/`.

### 1 (B, proven): A locust or beetle saved in mid-flight hangs in the air for good after the world is loaded
**In play:** quit by day while a locust or sun beetle (by night a rhinoceros beetle) is in the air. When you come back it hangs still above the ground and never lands, eats or flies again, until you go 64 blocks away. A locust flies to nearly every meal, so with a dozen round you one is often in the air when you quit.
**Where:** `A/PreyFlier.java:169`, `:207-219`, `:222-229`
**Proof:** carried on its flight it gets `setNoGravity(true)` (169). Minecraft saves that flag and reads it back (`Entity.java:1768-1769, 1878`). The flight itself and the doing are not saved (`SmallCreature.java:899-924`), so after the load `flight == null` and the doing is CALM. All three `setNoGravity(false)` (182, 215, 225) run only while `flight != null`. With no gravity it does not fall, so `footed()` is false: `go()` stops it and says true every time (`SmallCreature.java:530-534`). `standing()` is false too, so `goTo` and `flyAwayFrom` never take off (`PreyFlier.java:111, 138`). A hit does not free it either (223).
**Fix:** in `PreyFlier.readAdditionalSaveData`, after super: `setNoGravity(false)`. It then drops to the ground and goes on (no fall damage). This also frees the ones already stuck in old worlds. No change to play. (A `/summon` with `NoGravity:1b` would lose it.)

### 2 (B, proven): A locust or beetle killed as it crouches to take off flies away dead
**In play:** you walk up to a locust, it crouches, you hit it. The dying body then shoots off and glides up to about 5 blocks through the air in its death pose. The sun beetle and the rhinoceros beetle do the same from their takeoff, and one killed in flight flies on along its line.
**Where:** `A/PreyFlier.java:160-188`, `A/SmallCreature.java:749-751`, `:887`
**Proof:** a killing hit skips `hurtBy` (`SmallCreature.java:887` asks `isAlive()`), so `flight` stays set; no class here clears it in `die`. The body's `tick` goes on, and 749 moves a played-out one-shot on with no check for death: CHARGE to LAUNCH to FLY (`SavannaLocustEntity.java:92-94`). Minecraft still calls `travel` for a dead mob (`LivingEntity.java:2805-2821`), and `PreyFlier.travel` carries it along the line. Clip lengths: the crouch is 8 ticks plus 4 of blend, the body lies 15 + 4 + 20 = 39 ticks (`SmallCreature.java:848-850`), so it flies for 27 ticks or more at 0.175 blocks a tick.
**Fix:** override `die` in `PreyFlier`: after super, `flight = null; setNoGravity(false)`; and in `SmallCreature.tick` skip the played-out step when `isDeadOrDying()`. It then drops where it was killed, as the dragonfly and the cicada already do.

### 3 (B, loop proven, how often it is met likely): An insect whose nearest plant or bush cannot be reached stands there all day and plans a route every tick
**In play:** a shield bug, cricket or beetle beside a fenced garden, or under a two-block ledge with grass on it, walks to the fence or the foot of the ledge and stands there till its hours end, not eating. Each one costs a full route search every tick, so a few of them make the server slower.
**Where:** `A/PreyInsect.java:806-816` (food), `:688-698` (its hiding place), `A/FieldCricketEntity.java:701` (his calling place), `A/SmallCreature.java:543-548`
**Proof:** the give-up branches run only when `go` says false. `go` asks `GoExactly.to`, but Minecraft returns the best partial route to a place it cannot reach (`PathFinder.findPath`, the `optional` at its end) and `moveTo` says true for any route with a step in it (`PathNavigation.java:203-225`). So "no way there" is almost never seen. At the partial route's end `customServerAiStep` clears `sentTo` (too far off, `SmallCreature.java:611`), `onTheWay()` is false, and the goal's next tick calls `go` again. The spot is never put in `ate`, so it stays the nearest one. An unreachable goal is also the dearest search: it uses up its whole allowance (16 nodes for each block of FOLLOW_RANGE: 192 to 320). A flier is caught too when the spot is nearer than its `walkUpTo`.
**Fix:** in `SmallCreature.go`, after a found route, look at `getNavigation().getPath().canReach()`. When it is false and the insect already stands at the route's end (one node, or its end is the block it is in), stop and return false. The give-up code already there then does the rest. Longer partial routes must stay allowed (a bush up to 16 blocks off with FOLLOW_RANGE 12 is walked to in parts). In play they only move on to other food.

### 4 (C, proven): A cicada that is saved falls off its tree at every load
**In play:** a cicada from a spawn egg, or one you named, is on the ground at the foot of its tree each time you load the world, and flies to another tree two seconds later. The ones that come by themselves are never saved, so they are not touched.
**Where:** `A/CicadaEntity.java:784-801`, `:296-305`
**Proof:** it sits 0.01 off the bark (`CLING`). `settle` looks for bark from `position - 0.5 out`, and `barkAt` starts its line 0.45 out from there, so 0.05 blocks behind the cicada: 0.04 inside the wood. Minecraft answers a line that starts inside a shape with an "inside" hit (`VoxelShape.java:168-175`), which `feel` refuses (300). The look 0.3 higher starts inside the wood too, and the other three sides look past the trunk. `best` stays null: `fallOff()` puts it on the ground.
**Fix:** in `settle`, also try `barkAt(level(), position(), out)` for each side (its line then starts 0.45 out in the air). No other change.

### 5 (C, proven): A dragonfly goes on sitting on a perch that is gone
**In play:** break the grass, reed or lily under a resting dragonfly at dusk, at night or in rain, and it sits on nothing in mid-air until the morning or the end of the rain. By day it darts off from you first.
**Where:** `A/DragonflyEntity.java:349-365`
**Proof:** `perched` sets it on the saved `perch` every tick and never reads the block there; outside its hours 362-364 hold it with no end, and `watch` returns at once (931).
**Fix:** in `perched`, every 20 ticks, look whether there is still a plant top or firm ground under `perch` (the test `settleWhereItIs` makes). If not, `perch = null` and `hold(HOLD_SHORTEST)`: it then looks for another perch, at night too.

### 6 (C, proven): The field cricket's second and third hop are often lost while you stand near
**In play:** touched, it should hop away one to three times. With you still within 4 blocks it often hops once and lies flat beside you.
**Where:** `A/FieldCricketEntity.java:507-509`, `:346-357`, `:290`
**Proof:** `hopTo` is cleared at tick 19 of the hop, but the next hop is started by `after(HOP)` at the end of tick 20 (clip 16 + blend 4). In between, `busy()` is false, so on tick 20 `AlarmGoal` can start (goals are looked at every second tick, `Mob.java:779-794`) and `startled` sets HUSH over HOP.
**Fix:** let `busy()` also say true while `doing() == HOP && hopsLeft > 0`. It then hops as written.

### 7 (C, proven): A field cricket touched while slipping into its plant can later freeze flat for good
**In play:** rare: a cricket lies flat and silent in the open and never moves again until something comes near it.
**Where:** `A/FieldCricketEntity.java:374-385`, `:588`
**Proof:** touched or hit during SLIP_IN, `flee` starts a hop but leaves `slipTo` set, and `slipping()` clears it only while the doing is SLIP_IN (483, 526). If it next hushes with no plant within a block, `slipIn` returns early (364), and `HideGoal.tick` returns at `c.slipTo != null` on every tick. HUSH never ends by itself (297-299), and the goals below HideGoal never get their turn.
**Fix:** `slipTo = null` in `flee`. No change to play.

## Checked and sound
- Coming back over a long game: the locust, sun beetle, shield bug and armored cricket share one capped group (40), the rhinoceros beetle (4) and the dragonfly (1, sometimes with a mate) have their own. All go past 64 blocks, none breeds, none can pile up or run out.
- `InsectStock`: capped round each player, one of a kind a second at most, dropped past 48 blocks, never saved unless named, its list cleaned each second and forgotten at server stop; it reads only loaded land.
- No eggs, nymphs or larvae exist for these kinds yet; the dragonfly's laying is only a show, so nothing of that is lost on a save.
- `InsectVoices`: a voice stops when its insect stops, dies, goes, is too far off or the world is left; none plays twice, and voices come back after a sound reload.
- Crickets in bushes: a broken or burned bush drops them and they look for another place; at most one insect to a roost; a reload only drops them to the ground.
- A cicada whose bark is cut, dead or charred leaves within half a second, or drops to the ground when there is no other tree.
- Searches for food, water, perches, bark and bushes ask `LandReady` first; the dragonfly's darts stay within the next chunk, which is always loaded round a ticking animal.
- Rhinoceros beetle contests end when a rival dies, leaves, flies or is unloaded, and after 15 seconds at most.
- Dragonflies save and reload well, perched or in the air; spectators frighten nothing.

## Files read in full
DragonflyEntity, CicadaEntity, FieldCricketEntity, RhinocerosBeetleEntity, SunBeetleEntity, PicassoShieldBugEntity, SavannaLocustEntity, PreyInsect, PreyFlier, InsectStock, BeetleFlight, BushClimb, SlowWalk, Wariness, SongHours, SingingInsect, CicadaRenderer, DragonflyRenderer, InsectVoices; ArmoredGroundCricketEntity from line 40 (above it only imports and the class comment). In part: SmallCreature, HoverFlight, Placement, GoExactly, TrueFloors, LandReady, BushHides, SavannaEvents, SavannaMobCategories, SavannaEntities, RiverZones, BigSavanna, and the spawn files.
