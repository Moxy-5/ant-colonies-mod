Read (second, slower read): `WarthogEntity`, `WarthogGoals`, `WarthogDen`, `WarthogBurrow`, `WarthogBirths`, `HomeGroup`, `NestLane`, `LeopardTortoiseEntity`, `LeopardTortoiseGoals`, `Grazing`, `HeavyTurn`, `SlowWalk`, `AnimalLife`, `GroundTop`, `LandReady`, the four warthog burrow blocks and `BurrowBlocks`, `WarthogFamilyFeature`, `DryWallowFeature`, the drawing classes of both animals, their life, loot, spawn and feature files, both plans, the first read and the fixes of R14-3 to R14-7. Minecraft's own code for damage, knockback, leads, swimming and world making. Nothing was run.

S = `savanna/src/main/java/com/antcolonies/savanna`. No grade A.

### 1 (B, proven): a warthog struck in its burrow does nothing: it lies there till it is dead
**In play:** go down the hole at night (you have to crouch in the tunnel, so the sow never notices you), or dig down into the chamber, and hit them. No warthog wakes, runs or turns its tusks. You can kill the whole family one after another in their beds. By day the same goes for a family hiding after a flight.
**Where:** `S/animal/WarthogEntity.java:763` (with `:271-273`), `:838-844`; `S/animal/WarthogDen.java:357-391`, `:435`, `:448-451`, `:601`
**Proof:**
- `hurt` answers a blow only `if (hit && ... && free())` (763). `free()` needs `den() == OUT` (272). Inside, or on a line, nothing at all follows: no flight, no tusks, and no call to the mother (771-776 is inside the same `if`).
- `tick()` returns at 838-844 for one that is not free, so its watch (`WarthogGoals.look`) does not run either.
- Inside, the only watch is `dangerNear` at the mouth. At night it leaves out a crouching player (435). The tunnel is 1.5 blocks high at its top end (`WarthogBurrow.tunTop` 227-229 under the lip and the turf), so Minecraft makes a player there crouch.
- A player who stands up in the chamber may be noticed. Then the sow only walks up to the mouth and looks out: her charge needs the player in the open trench (frame z 0 to 5, 448-451 and 601). The piglets lie on.
- The chamber's roof is not looked at by `whole` (`WarthogBurrow.java:598-610` reads only the dug cells), so digging in through it wakes nobody either.
- Each blow also shifts the lying body: the knock is carried out once with no walls (`noPhysics`, vanilla `Entity.move` 620-621) before 362 stops it, and inside nothing puts it back on its bed.
**Tried to refute:** the plan's part D (a broken-in burrow, not built) covers waking when the roof is broken, not being hit. No other goal runs: every goal asks `free()`. The first read did not name it.
**Fix:** in `hurt`, when it is inside or on a line and its burrow is whole: the family wakes, each starts its line out (`followOut` / `outFromMouth`), and the grown one hooks at a survival player within reach first. The smallest version: `den.leave` for the whole family, then the usual flight or tusks. It changes play: a burrow can no longer be emptied for free.

### 2 (B, proven): the piglets laid with new land never know their mother, so about when they are grown the sow is mostly put out of her own burrow, and a son at its head stops the births
**In play:** a week or so after you find a new family, its sow sleeps out on the grass at night while one of her grown children lies in the burrow. If that one is a son, no boar comes to the family any more, though the sow is alive and well.
**Where:** `S/worldgen/WarthogFamilyFeature.java:167-169`, `:243`; `S/animal/WarthogBirths.java:65-83`; `S/animal/WarthogDen.java:172-190`
**Proof:**
- `add` ends with `level.addFreshEntity(w)` (243). In world making that is `WorldGenRegion.addFreshEntity` (319-325), which calls `ProtoChunk.addEntity` (190-196): the piglet is written to NBT there and then. `piglet.setMother(sow.getUUID())` comes after (169) and changes an object that is thrown away. (R13-1's and R14-12's fault. The first read says the warthog is free of it; it is not.)
- So `motherId` is null for every laid piglet, and `underMother` is false for good (66-68).
- They are grown 6.7 to 8 days on (laid 0 to 1.3 days old, `LifeNumbers.spawnYoungAge`; 4 + 4 days). From then on `leader` takes the lowest id among the sow and all her grown children (177-183). With 2 to 4 children the sow stays leader only 1 time in 3 to 5.
- Not the leader, she does not go in (`sleepsIn`, 188-190) and is no `breeder` (82). A son at the head is no breeder either (79), so nobody in the family is. He leaves only if a boar home with room is loaded within 160 blocks (`leaveHome` 220-248).
- R14-13 needs the mother dead. This happens with her alive, in every laid family.
**Tried to refute:** `setMother` is called nowhere else for them. `mother()` falls back to the nearest grown female, which hides the fault while they are young. The game test `newLandDigsTheFamilysBurrow` lays into a living world (a `ServerLevel`), where the late `setMother` does work, so it cannot see this.
**Fix:** hand the mother's id to `add` and set it before `addFreshEntity`. Families already laid keep the fault; R14-13's fix (a grown female leads before any male) would mend most of it for them. It plays as the plan says.

### 3 (B, proven): a tortoise whose bed, shade or water lies just past a fence walks against the fence for hours
**In play:** pen a leopard tortoise in with tall grass or a bush right outside the fence. At dusk it walks up to the fence and goes on walking on the spot all night instead of pulling into its shell. The same happens at midday with a tree's shade just outside, and from 15:00 to 18:30 with water just outside. The same again next day.
**Where:** `S/animal/LeopardTortoiseGoals.java:200-203` (rests), `:280-282` (drink)
**Proof:**
- `findCover` (`ScrubHareGoals.java:294-318`), `shade` and `bank` pick the nearest spot by distance alone, with no thought of a way there.
- The route to a spot out of reach ends at the nearest point. Beyond a fence that is about 1.6 blocks from the spot's middle (half the post 0.125, half the tortoise about 0.45, and 1 block).
- Then `isDone()` is true and `within(t, spot, 2.0)` is true, so line 203 sends it straight on, every goal tick. This branch counts no tries and has no time limit; the way out (`++tries > 3`, 204) is on the branch it no longer reaches.
- It is never `within 0.4`, so `want(posture)` (191) never comes. The rest ends only when its hours do (`canContinueToUse` 170-172). The drink is the same: `drankDay` is not set, so it ends only at night (242).
- R14-7's fix gave the last bit straight on a limit (`STRAIGHT_ON`) in `GrazeGoal` only.
**Tried to refute:** a spot more than 2 blocks past the fence is given up after 3 tries, and in the open the route leads round. Minecraft's own stuck check watches routes only, not a wish handed to the move control. The warthog has the limit (`STRAIGHT_MOST`).
**Fix:** give both branches the grazing's limit: after `STRAIGHT_ON` ticks of straight on, the rest is taken where it is (`spot = null`) and the drink is given up for the day. No change for one that can get there.

### 4 (B, proven): a piglet killed at one blow alarms nobody
**In play:** shoot a piglet dead with a full-drawn arrow from 15 blocks: its mother and the others graze on beside the body. Kill one with an iron sword: the sow never turns her tusks on you, she only runs because you stand near.
**Where:** `S/animal/WarthogEntity.java:763`, `:770-776`, `:484-495`
**Proof:**
- Everything a blow sets off (the family's flight at 769 and 778, the mother's tusks at 771-776) is under `if (hit && ... && isAlive() ...)` (763). A blow that kills leaves `isAlive()` false.
- A piglet has 16 x its size in health (489): 5 to 7 in its whole piglet time (sizes 0.33 to 0.44). An iron sword does 6, a full-drawn arrow 6 to 10.
- Nothing else tells the family: there is no `die` override, and `look` sees only dangers within their own reach (a player 7 blocks to run, 12 to notice).
**Tried to refute:** near the player `look` does send them running, so with a sword only the mother's charge is missing. From farther off nothing at all happens. A blow that only wounds works as planned.
**Fix:** ask `isAlive()` only for the struck one's own answer, and let the family's flight and the mother's tusks follow a killing blow too. This is what the plan says ("a sow whose piglet is hit").

### 5 (C, proven): warthogs that become grown while they sleep in the burrow walk out through the earth and over its roof
**In play:** on the morning after a litter has grown up in the night, the young ones pop up on the grass over the burrow, walk a step or two there, drop back into the tunnel, and come out of the hole in one clump with their mother. The same happens that night if something comes to the mouth.
**Where:** `S/animal/WarthogDen.java:364-367`, `:382-387`, `:261-264`, `:205-206`, `:660`; `S/animal/WarthogBurrow.java:232-244`
**Proof:**
- Inside, the den asks only `w.grownUp()`, not who leads (364, 382). A young one grown since it lay down gets the leader's line `leadOut` (or `nightWatch`), made to start from the doorway: straight to (0.5, 6.0).
- From a piglet's bed that straight line leaves the chamber through its wall. For any point off the tunnel and before z 9 `floor` gives 0, the grass's height (243), and `place` puts it there (660), 4 blocks up.
- From the bed at (2.4, 9.7) that is 2.3 blocks, about 28 ticks at 1.6 blocks a second; from (2.45, 11.1) 23 ticks; from (1.5, 10.35) 11.
- Back down from a night watch, `bed(w)` is the sow's for every grown one (205), so they lie down inside each other.
- How often: once a litter, when its birthday falls between 17:30 and 7:00 (a little over half of them). A litter is one age, so all of it at once.
**Tried to refute:** `AnimalLife.tickEvery` counts age for every animal, asleep in the burrow too. Nothing moves a grown one out before morning.
**Fix:** in `tick`, take the leader's branch only for `leader(w) == w`; any other one inside takes `followOut`, and never the night watch.

### 6 (C, proven): with five or more young in a family, two of them share one bed and come out of the hole as one
**In play:** in the days when a first litter is half grown and a second one is born, two young warthogs come up the tunnel exactly inside each other and part only on the grass.
**Where:** `S/animal/WarthogDen.java:193-201`, `:317-332`, `:374-376`
**Proof:**
- `rank` is the place among ALL the family's young, modulo 4. The bed, the way out, the place in the queue and the wait (`r * OUT_APART`) all hang on it.
- Two whose places differ by 4 lie at one spot. Both see their mother set off in the same tick (374) and get the same line, so they are at the same point every tick to its end, with no pushing on the way (`isPushable`, `WarthogEntity.java:941-943`).
- A laid family of 2 to 4 piglets bred in its first days has 4 to 7 young from about day 4 to day 7.
**Tried to refute:** going in they start a second apart, so only the bed is shared then. The first read checked the modulo for array bounds only.
**Fix:** wait by the true place, not modulo 4 (`fullRank * OUT_APART`); and give a fifth to seventh young beds of their own, or a small shift.

### 7 (C, proven): a sow who loses the burrow's doorway while she carries never drops her litter, and can never be bred again
**In play:** nothing to see but a family that stays small: a sow the boar did visit never has piglets.
**Where:** `S/animal/WarthogBirths.java:124`, `:133-140`, `:90`, `:109`; `S/animal/WarthogDen.java:188-190`
**Proof:**
- With a whole burrow her birth needs `den() == INSIDE` (136). Only the leader goes in.
- If another grown one with a lower id comes to lead before her time (finding 2, or two sisters whose mother is dead), she sleeps out at the top. There `sleepsOut` stays false when she got home in 3 routes or fewer (`WarthogGoals.java:521-525`), so 135 still asks for the chamber.
- `carrying` stays 0 for good. `ready` needs it below 0 (90), so she is never bred again, even if she leads later without lying in; and she counts as two more against the family's room (109).
**Tried to refute:** if she comes to lead again, she goes in and gives birth. If she needed more than 3 routes home that night, she gives birth where she lies. Neither can be counted on.
**Fix:** in `lyingIn`, ask for the chamber only of one who sleeps in it (`WarthogDen.sleepsIn(w)`); any other gives birth lying at home, as a sow without a burrow does.

### 8 (C, proven): two boars of one home end up in one bed after a visit
**In play:** a boar who comes home late from a sow backs down into the burrow where his mate already lies, and in the morning the two come out as one.
**Where:** `S/animal/WarthogDen.java:172-190`, `:393-412`, `:256`; `S/animal/WarthogEntity.java:141`, `:393-399`
**Proof:**
- `leader` looks only among the family within 48 blocks. While one boar is off on a visit (up to 160 blocks), the other is the leader at home and goes in at 17:30.
- The late one comes within 48 blocks. If his id is the lower, he is the leader now, so `sleepsIn` is true. Nothing asks whether the doorway is taken. He waits at the top, finds no piglets, and backs in to the same `SOW_BED`.
- At 7:00 both are `grownUp` inside and start the same `leadOut` from the same spot in the same tick.
- Needs a home of two or three boars (a son has joined) and the one with the lower id out late.
**Tried to refute:** if the late one's id is the higher he sleeps out, as meant.
**Fix:** a grown one already inside stays the leader: in `leader`, prefer one whose `den() != OUT`.

### 9 (C, proven by the numbers, how often not settled): a tortoise afloat hardly moves
**In play:** a leopard tortoise that has walked or been pushed into water over its depth floats there almost on the spot, a block in about half a minute, and may spend its night there.
**Where:** `S/animal/LeopardTortoiseEntity.java:104`, `:348-359`, `:504-508`; `S/animal/SlowWalk.java:19-26`
**Proof:**
- Its plod sets a forward push of about 0.074. In water Minecraft takes 0.02 of that (`LivingEntity.travel` 2232, 2248): 0.0014 blocks a tick.
- What is left of it next tick is under 0.003 and is dropped (`aiStep` 2747-2757), so it never adds up: 0.0014 a tick is 0.03 blocks a second.
- `SlowWalk.keep` puts dropped speed back only `onGround()` (21), so not afloat.
- It does go in: it swims (`FloatGoal`), water is only a dearer square to its routes, and `nextPlant` picks grass up to 6 columns off, across a stream too. At dusk or midday, 3 routes that got nowhere make it rest where it is, in the water (204-205).
**Tried to refute:** running water carries it along, and wading with its feet on the ground it does get on. The faster animals are over the limit.
**Fix:** a swimming pace of its own (in water the push its `WALK_PACE` needs there), or keep the carried speed in water too. It then gets out at a slow paddle.

### 10 (C, proven): a warthog on a lead is dragged through the earth while it sleeps in its burrow
**In play:** tie a warthog to a fence post 7 to 10 blocks from its chamber, or stand at the mouth holding its lead at dusk: once it lies down inside it is pulled up through the ground and hangs there lying, asleep, till morning.
**Where:** `S/animal/WarthogDen.java:357-362`; `S/animal/WarthogEntity.java:315-319`
**Proof:**
- `runHome` and `NightGoal` never ask about a lead. A warthog can be leashed (`Mob.canBeLeashed`: all but monsters).
- Between 6 and 10 blocks the lead adds speed every tick (`Leashable` 141-143, 166-173), in the base tick, before travel. Inside it has `noPhysics` and no gravity, so travel carries it through the blocks.
- `den.tick` sets the speed to nothing only afterwards (362), and inside never puts it back on its bed (`place` runs on lines only).
**Tried to refute:** on a line `place` holds it. Past 10 blocks the lead breaks. Between, nothing stops it till it is within 6 blocks of the holder.
**Fix:** inside, set it at its bed's point each tick when it is off it (this also undoes finding 1's shifting); or drop the lead when it starts a line in.

### 11 (C, proven): a burrow covered over does not hold them: they walk out through the planks
**In play:** lay planks or a floor over the trench, or put a fence across its top, with the family inside. In the morning they come out through it.
**Where:** `S/animal/WarthogBurrow.java:296-306`, `:598-610`; `S/animal/WarthogDen.java:221-233`, `:659-667`
**Proof:** `whole` reads the trench's cells from one block under the grass down, never what stands on it or before it. The lines move by `setPos` with `noPhysics` and read no block. A block put INTO the trench does count, and puts the family out on the grass at once.
**Tried to refute:** at a line's end `standOnGround` lifts a warthog up to 2 blocks out of a block it stands in, so it is not smothered under a floor or by a low wall. In a wall 3 high at the very end of the line it would be.
**Fix:** before a line out starts, look whether the cells over the trench and before its top are open; if not, treat it as a burrow that is not whole. That changes play: they then stand out on top at once, as for a filled trench.

## Sound
- **The first read's fixes, read through:** R14-3 (orphans wait till it is clear, and go in at night with no leader), R14-4 (5 seconds and 15 seconds with no nearer, then another way or a night outside; the birth follows it), R14-5 (straight on, with a limit), R14-6 (land asked first, last answer kept), R14-7 (missed plants left alone, with a limit) are whole for what they name. Finding 3 is R14-7's twin in the tortoise's other goals.
- **Members lost at each moment:** the leader dead while she waits, holds or leads out leaves nobody stuck; newborns stay below their two days and then come out; the queue in the tunnel goes on when she is gone.
- **The burrow broken, filled or flooded** in any state puts everyone out on top within a second with body and gravity back; unloaded, it is taken as it was. Saved on a line or inside, each wakes in its place.
- **Clocks:** the day marks compare for "the same day" only, so a clock set back or stopped locks nothing; carrying and growing count loaded ticks.
- **Numbers:** the limit of 8 is asked at the visit and the birth; nothing can run away. Crocodiles spare the last grown female.
- **New land:** the burrow is dug in the last step of world making; site, wallow and spawn files agree. Names, loot and egg models are there.
- **The tortoise's shell, snap, hours, spawning and removal** are as planned. `NestLane` is the martial eagle's (its nest's way in), not the warthog's; read, no fault in it.
- **Client:** nothing trusts a missing thing; no client class is reached from the server.

## Not reached
- The clips and models themselves, the mud coat's drawing layer, and `WarthogCommands` (ruled out by the brief).
- The python's hunt and the crocodile's hold were read only where they touch a warthog.
- I did not follow every other world-making feature to see whether one could lay something into a neighbour's fresh trench.
- How often finding 9 happens in the world is not known.
