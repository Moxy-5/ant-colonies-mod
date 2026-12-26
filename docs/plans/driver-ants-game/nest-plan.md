# The driver ants' nest, colony and hunt: the finished plan

Written 23 December 2026. Nothing here is built or run.

- **F** = `framework/src/main/java/com/antcolonies`, **S** = `savanna/src/main/java/com/antcolonies/savanna`.
- **Line numbers** are from the copy `driver-ants-joined-a8ddf6` at 4304faf50, unless marked. **[C]** = the curtain session's copy `driver-ants-curtain-6ed847`, at about its first commit 4d22ef13a; its files still change.
- **[read]** = I read the lines myself. **[report]** = taken from the helpers' reports, not read again. **Pick** = my choice. **Guess** = not proven.

---

## 1. What the player sees

1. **They arrive.** A queen and 20 workers walk the last 6 blocks to a tree. She stops at the trunk, four ants pressed round her.
2. **They dig.** Two ants stand at the soil and swipe. Whole cubes leave the wall, crumbs fly onto a loose pile, others carry loads out to a heap that grows round the foot of the tree. First one sloping hole on one side of the tree, then the start of the room under the trunk. About 20 minutes, through the first night too.
3. **She goes in.** She walks down the slope into the room and lies down. Then the first ants climb up and hang over her; the curtain fills over a few minutes.
4. **By day** the room is full: queen in the middle, eggs and grubs along her sides, the curtain thick.
5. **At dusk**, still in light, the curtain thins. Ants stream out of the open holes, join one trail in front of the tree, search 8 to 12 blocks off and come back the same way with crumbs. They greet as they pass. A carrier lays her crumb down beside the grubs, where it is eaten.
6. **It grows.** At 70 ants the second hole opens on the other side and the room gets longer. At 110 and at 150 two more columns open towards the front. At 150 it is 4 wide, 3 deep, 2 high.
7. **Every nest differs:** which way it faces, which hole comes first, how long the slopes are, where the wall has niches, how the heap lies.

One room, two holes. No larder, no gate, no outpost, no second room.

---

## 2. The nest in numbers

### 2.1 One set of directions

**The nest uses the curtain's own directions, so nothing is ever mirrored in sums:**
- z grows to the **front** (where a player would look in). x grows to `front.getCounterClockWise()`, as `CurtainRoom.build` does [C, read].
- Cells count -2 to 1 in x, -1 to 1 in z. y = 0 is the open cell on the ground at the trunk; the room's floor cells are y = -4, its upper cells y = -3.
- The curtain's middle is the floor point at x = 0, a block edge, in the middle of row z = 0.

### 2.2 The room

| Ants | Dug at this stage | Cubes on flat ground |
|---|---|---|
| 20 | first hole; three columns of floor, two deep (x -2 to 0 if the left hole is first, else -1 to 1; z -1 and 0) | 288 + 768 = 1,056 |
| 70 | the fourth column (z -1 and 0); second hole | 256 + 288 = 544 |
| 110 | two front columns (z = 1) | 256 |
| 150 | the last two front columns | 256 |
| each stage | its niches and ragged edges, last | about 60 to 120 (pick) |

- Stages never go back. Which front columns come first is from the seed.
- **Floor and roof are never cut.** Two blocks of soil or wood lie over the room.
- **Queen:** her front end 0.3 to the head side of the middle, so that her body is centred. Her entity stands near her front; her belly boxes reach 0.77 back (DriverAntQueenEntity.java, first lines) [read]. The 0.3 is a guess, set it by eye. Her head points away from the first hole.

### 2.3 The sculpted walls, from the first cut on

They belong to `DriverPlan` and to the very first `driver nest`, not to a later step.
- 3 to 5 **niches** from the seed, bitten outward, 2 cubes deep, at most 6 of the 16 squares of any one block's face. Two next to each other over a block border make a wide one.
- **Ragged edges** one cube deep, in the upper half of the walls.
- **Never inward.** Soil left in the corners cost the queen 4 of 12 cells in a trial with the real planner [report]. It would also stop ants climbing: a cell with any soil in it is not open (LevelCellMap.java:52-64) [read].
- None in the front wall (z = 2, the window's place) and none beside a hole.
- **Check once, offline:** run the planner over 200 seeds on pretend ground. Every foothold that can be reached from the door must have a way back. If niches 2 deep fail, raise them one cube off the floor; if that fails, make them 1 deep.

### 2.4 The holes

- `SoilRampBlock` slopes in the back row (z = -1), one block wide: from x = -3 to the left, from x = 2 to the right, up to daylight, 3 to 7 blocks. The open block over each ramp is dug too.
- No 8-pixel tunnels: the queen does not fit them (`fitsSmallTunnels`, AbstractAntEntity.java:2486-2497) [read].
- Soil without a ramp of its own gets the dirt ramp (`SoilRamps.carved` gives null, SoilRamps.java:62-66) [read].

### 2.5 The place

- **Hard rule: the room lies under the trunk.** The trunk's middle is within one block of the queen's place, seen from above, with a hole on each side of it.
- Nearest trunk within 16 blocks (blocks of `TreeBlocks.TREE_WOOD` or the game's logs). Eight tries a tree: four fronts, either hole first.
- Every block to be dug: in a new block tag `antcolonies:driver_nest_soil`. **Not the shared `diggable`:** that also holds rotten wood, heaps of pulp and frass and many falling river sands [read].
- Beside and over the plan: no water, no lava, nothing that falls. The roof may be soil or wood, but whole.
- 48 blocks or more from every other colony (they would be foes, Fights.java:55-70) [read].
- Nothing fits: the command says why in words.
- **The colony's centre** is the ground cell at the trunk's foot, on the front side: where the queen waits. Never a hole's mouth, because the centre can never change (Colony.java:44) [read].

### 2.6 What the shared code is told

`Nest.settle(site, rooms, ramps)` (Nest.java:137) [read], called again whenever the set of open cells changes. Two rooms over the same space, both with centre cell (-1, 0):

| | QUEEN | NURSERY |
|---|---|---|
| `room` | every open floor cell, the door cell last | open floor cells of rows z = 0 and 1 |
| `wayIn` | the door cell only | the door cell only |
| `cells` | floor and upper cells, plus finished ramps and the open blocks over them, **only finished ones** | the same |

- **The door cell** is the first room cell inside the first hole: (-2, -4, -1) for the left one, (1, -4, -1) for the right one. If it is itself blocked, the next open cell of the back row takes its part, so a stone there does not shut the home either. It must touch the first nursery cell sideways, or the nursery is empty (Nest.java:827-840) [read]. Each list goes on in the order the cells are reached.
- **Once a second** the list is made from the cells that pass `Nest.isDugOut` now (Nest.java:795-801). So one torch or stone takes away only its own cell and never shuts the home. Only when all the nest's land is loaded: an unloaded cell counts as not dug (line 796).
- `ramps` gives each ramp cell its high side, so that shared repair makes ramps, not holes.

---

## 3. Digging

**One job** (`DriverPlan.Job`) is one block of a slope, or in the room one floor cell with the cell over it: two parts, each a block and the cubes of it that go. Jobs are in one fixed order.

**A job is done when the ground says so:** `CutSoils.remaining(level, block) & cubes` is empty for every part, or a ramp block stands there. A torch counts as empty (CutSoils.java:77-85) [read], so nobody comes back for ever. Never trust the news or a version number.

### 3.1 The order
- **Slope,** from the top down. A ramp block: she stands on its near end and takes the far quarter, 12 cubes. The rest of the 24 caves in and the ramp block is set. Its top then keeps 12 of 16 squares, and 10 are enough for a floor (LevelCellMap.java:39, 82) [read]. The open block over the next ramp is dug from the side.
- **Room,** one floor cell with the cell over it as one job of 128 cubes, from the side, foot first. She strikes at the foot; what is above comes down with the next swipes (each swipe takes the lowest cubes left in her column, in whichever of the two blocks they are). The floor stays whole, so nobody is trapped [report, tried with the planner].
- **Niches and edges** last in each stage.

### 3.2 One digger
1. She walks to the finished cell beside the job.
2. **The last steps are our own** (`DriverStep`): straight to 0.047 / 0.080 / 0.174 from the face (small, medium, soldier; `clips.md`, section 3), and later on into the half-dug block. The shared `stepToward` will not step into a cell that is no whole floor (AntNavigator.java:400-411) [read].
   `DriverStep` moves her a little each tick over flat floor if the space is free.
3. Each tick she also asks `stepToward` for the point where she is. That sets `closedIn` (AntNavigator.java:414), and one that is closed in is never shuffled aside by her neighbours (AntNavigator.java:1929) [read].
4. `act("dig")`. At the clip's break moment `CubeDig.dig(level, colony, block, cubes, null, ant, CubeDig.NO_VERSION)`: **small 1, medium 2, soldier now and then 4 cubes.** Sound and crumbs are ours to make. (Now the cubes leave the block 3 ticks before her first stroke and stand there still as loose bits: section 15, "What is seen of it".)
5. Then `side_l` or `side_r`, 0.094 sideways to the next column, as in the approved film, moved by `DriverStep` at the clip's own speed. This also cures "the same clip twice does not start again" (`clips.md`, section 1).
6. Both columns done: one cube forward.

### 3.3 Pile, loads, heap
- **Pile:** a saved number, 0 to 24 cubes, drawn by a small unsaved entity. Too much: the digger calls (section 15).
- **Load:** 6, 10 or 16 cubes by her size, scooped hug by hug, `load`, `setCarriedBlock`, `carry` on the way, `drop`.
- **Heap:** one `SpoilBlock` layer a load, on the lowest cell of the ring round the tree. Neighbours differ by at most 2 layers. Never on wood, never in the 3 blocks before a mouth or within 1.5 blocks of the waiting queen. It sinks by about a layer in 11 days (SpoilBlock.java:33) [read]; fine.

### 3.4 Places and pace
- 2 places in a slope, 4 in the room, each a standing spot of its own with half a block of wall, kept for 30 seconds and forgotten on load. Carriers wait a cell back.
- About 5 seconds a swipe with the side step, three quarters of the time at work: slope 8 minutes, room 11 (a sum, not measured). `pace` is one number.
- Digging goes on day and night, also beside the first hunt.

### 3.5 Never jams
| What happens | What the code does |
|---|---|
| Stone or planks in a job | skip it, settle without it, look again after a minute |
| It blocks the first slope before any room is dug | the other hole becomes the first |
| Water beside a job | leave the job closed |
| Land not loaded | wait |
| An ant has no way for 10 seconds | set her on the nearest finished floor; before there is one, at the mouth |
| A digger or carrier dies or is folded away | her place is free after 30 seconds, her load is lost |

---

## 4. The colony

### 4.1 Members
- `DriverAntEntity` and `DriverAntQueenEntity` join a colony the way `MatabeleEntity` does (:315-332, 460-487) [read]: +1 on joining, -1 in `die`.
- **Real ants: 120** (`real_cap` and `crew` 120, `max_workers` 150; 80 until 24 December 2026, raised for a fuller raid). 100 driver ants took 8.0 ms where 100 Matabele took 11.4 (`bodies.md`). `/antcolonies driver real <n>` changes it through `Population.setStress` (Population.java:126) [read]; `driver_life` saves the number and sets it again after a load.
- The others are numbers: they are the ants "in the curtain".
- Workers' hunger off: `setHungerOn(false)` where the part is made (the field starts as true and is not saved, Colony.java:56) [read].

### 4.2 Eggs, grubs, growth
- `laying`: 800 / 800 ticks, 1 food an egg. All three fields are needed or the file does not parse (SpeciesProfile.java:945-950) [read]. `larva_meal` 3, `hatch_ticks` 3600, `max_young` 8.
- **The queen must call `layInStream` and `layStreamEgg`, as the termite queen does** (TermiteQueenEntity.java:167-174). The Matabele's `layCarriedEgg` gives false for a species with `laying` (QueenCare.java:334) [read].
- 30 eggs a day: from 20 to 150 in about 4½ Minecraft days (a sum). A young one takes about 4,500 ticks, so 5 or 6 lie there at a time and `max_young` does not brake; it would at 6,400.
- **Eggs must not lie inside her.** The shared code puts them in a block's exact middle (Brood.java:449) [read]. Once a second our part moves each placed egg and grub to 0.35 beside her line, in the same block. The nurse's reach is 0.9, so feeding still works.
- What makes a real heap of brood is drawn: `BroodHeap` of the curtain session.
- **Nurses:** `mayDo(NURSE)` is true for any small ant, whatever job her age gives her, and for medium ones only while no small one is real. So growth never hangs on ages. `mayDig` asks for the build and what she does now, never the shared role.
- **Food** is one saved number in `driver_food`: starts at 60, at most 400. No block, no store room.

### 4.3 The queen
- Waits at the trunk until `roomReady()`, then walks the slope, lies down, turns her head the right way.
- `DriverQueenGoal`, not `QueenToRoomGoal`: that one steers to a block's middle (QueenToRoomGoal.java:52-65) [read].
- She takes no harm from soil or blocks (`IN_WALL`). If her place is blocked she goes to the nearest finished floor.

### 4.4 The curtain
- One `LivingCurtain` a nest, put down when she first lies in her place, facing the front. `DriverCurtain` keeps its id, makes a new one if it is gone, takes away a second one, and takes it away when the colony ends.
- **Ants in it** = its places x (0.15 + 0.85 x (members - 20) / 130), between 15% and 100%. It starts at 0 and fills over about 3 minutes.
- Call `setAnts` only when the number changes: each call sends the whole state and brings struck ants back [C, read].
- `setNight(true)` while the hunt is out, by the real hunt, not the clock. `setReal(0)`: real ants in it are the user's choice in the morning. A few of the colony's real ants may hang from the ceiling beside it (`AntWanderGoal.hangsFromCeilings`).

### 4.5 The hunt
- **Clock:** out at 11,000, home at 22,300. Only when `roomReady()`: during the first dig nobody hunts.
- **Who:** all real ants but 12 and those digging; at 20 ants 8 stay.
- **One trail, both ways:** each open hole has a short leg to a joining point 3 blocks in front of the tree, and one leg goes on to a spot 8 to 12 blocks off, away from other colonies. Ants leave by both holes in turn and come home by the nearer one.
- **The trail** is the route the first ants really planned and walked. The others walk that route with `AntNavigator.follow(route, speed)` (AntNavigator.java:376) [read]: one search for all. Only tests use `follow` today, so try it early.
- One ant sets out every 5 ticks. Out there `look`, then `pull`, then home with a crumb.
- **Home:** she stops at the grubs and plays `drop`; the crumb lies there about 5 seconds, then food goes up by 1. Then out again.
- **Greeting** plays by itself when two walk toward each other in the open (DriverAnt.java:155-178). A loaded ant refuses it today (`greets`, line 140) [read]. `clips.md` allows it: drop that condition for the open trail.
- A walk fails twice: she goes home by a plain walk. Still stuck out of sight for 3 minutes: the shared `Strays` takes her home (Strays.java:52-90) [read].
- **After a load there is no hunt:** everybody walks home, the next one is at the next dusk.
- `forage_at: []` keeps everyone in; our `mayGoOut` lets out those who hunt, dig or carry, and everybody until there is a room.

### 4.6 The player is away
- Away begins with no player within 80 blocks for a minute (AwayLife.java:60, 69) [read]. Workers become numbers; she stays.
- **Nothing is dug while away, and nothing is counted.** The part only notes that it was away (`ticksAway`), saved.
- **On return**, with the whole nest loaded and the queen found: finish the stage the colony's number calls for, in one go, unseen; put her in her place; then the heap; then the shared code brings the ants out into the room. A room is therefore always there and nobody has to be brought out beside a hole.
- `backAt()` is not a sign for this: it is also set after an ordinary load (AwayLife.java:569-574) [read].
- If the player leaves before she is in, no egg is laid for that absence (NestLife.java:65-70) [read]. Accepted.
- Away food: 1 every 200 ticks.

### 4.7 Goals of a colony ant, first wins
Float, ScurryOff, hunt, carry load, feed queen, feed grub, carry egg, dig, go inside, wait at nest, press round the queen, feelers, stroll and rest.
No `DigGoal`, `StoreFood`, `GatherFood`, `NapGoal`, `GroomGoal`, `AllogroomGoal`, guard posts.

---

## 5. Interfaces, exact

```java
package com.antcolonies.savanna.driver.nest;            // digging session

/** A nest on paper. Directions as in section 2.1; cell y 0 = the open cell on the ground at the trunk. */
public record DriverPlan(BlockPos ground, Direction front, long seed, boolean leftFirst, int rampLeft, int rampRight) {
    public static final int LEFT = 0, RIGHT = 1;
    public enum Kind { RAMP, ROOM, BITES }
    /** These cubes of this block go ({@code CubeMask} bits). */
    public record Part(BlockPos block, long cubes) {}
    /** One thing to dig, its parts from the lowest up. {@code high}: a ramp's high side, else null. */
    public record Job(int stage, Kind kind, List<Part> parts, @Nullable Direction high) {}

    public static int stageFor(int ants);               // 0 to 3: 20, 70, 110, 150
    public Direction right();                           // front.getCounterClockWise()
    public BlockPos cell(int x, int y, int z);
    public Vec3 point(double x, double y, double z);    // the curtain's own coordinates: 0 0 0 = middle of the room's floor
    public Vec3 queenPlace();
    public float queenYaw();
    public BlockPos waitPlace();                        // at the trunk's foot, also the colony's centre
    public BlockPos mouth(int hole);                    // the open cell before the slope
    public BlockPos door(int hole);                     // the first room cell inside it
    public List<Job> jobs();                            // all stages, in digging order
    public CompoundTag save();
    public static Optional<DriverPlan> load(CompoundTag tag);   // never throws
}

public final class DriverSite {
    public record Found(@Nullable DriverPlan plan, String why) {}
    public static Found near(ServerLevel level, BlockPos feet, long seed);
}

public final class DriverHome {                         // colony part "driver_home", tick 140, away tick 88
    public static Optional<DriverHome> of(Colony colony);
    public void begin(ServerLevel level, DriverPlan plan);
    public void cutNow(ServerLevel level, int ants);    // everything up to that stage, and the heap
    @Nullable public DriverPlan plan();
    public int stage();
    public boolean roomReady();                         // slope and start room finished: the queen may go in
    public boolean holeOpen(int hole);
    public List<BlockPos> holeWay(int hole);            // mouth down to the door cell, both included
    public AABB openRoom();                             // the open box in the curtain's coordinates
    public boolean hasWorkFor(DriverAntEntity ant);
    public boolean isWorking(UUID ant);                 // digging or carrying now
    public Vec3 nearestFloor(Vec3 from);                // for the rescue
}

/** A loose heap to look at: soil at a wall, or a crumb of food. Never saved. */
public final class SoilPile extends Entity {
    public static SoilPile put(ServerLevel level, Vec3 at, BlockState look, float size, int ticks);  // ticks 0: until removed
    public void setSize(float size);                    // 0 to 1
}

/** Our own small steps over flat floor. False when the space is not free. */
public final class DriverStep {
    public static boolean toward(DriverAnt ant, Vec3 point, double blocksATick);
}
```

```java
package com.antcolonies.savanna.driver.life;            // colony session

public final class DriverRules {
    public static boolean mayDig(DriverAntEntity ant);  // by build and what she does now, not by the shared role
    public static boolean mayGoOut(DriverAntEntity ant);
}
public final class DriverFood implements NurseFood {    // part "driver_food", tick 145, away tick 89
    public static Optional<DriverFood> of(Colony colony);
    public int count();
    public void add(int pieces);
}
public final class DriverHunt {                         // part "driver_hunt", tick 150
    public static Optional<DriverHunt> of(Colony colony);
    public boolean isOut(UUID ant);
    public boolean isOn();
}
public final class DriverLife {                         // part "driver_life", tick 155: curtain, brood places, real number
    public static Optional<DriverLife> of(Colony colony);
    public void setRealAnts(int count);
}
public final class DriverColonies {
    /** nestCut false: they arrive and dig. True: the nest of this many ants is cut and everybody is at home. */
    @Nullable public static Colony make(ServerLevel level, Vec3 queenAt, DriverPlan plan, int workers, boolean nestCut);
}
```

```java
package com.antcolonies.savanna.driver;                 // animation session

public final class DriverClips {
    public enum Moment { DIG_BREAK, DIG_DOWN_BREAK, LOAD_UP, DROP_GO, PICK_UP, FEED_GIVE, EGG_OUT }
    /** The clip if this ant has it, else the stand-in. */
    public static String or(DriverAnt ant, String wanted, String standIn);
    /** Ticks from act() to the moment, the 3 ticks of blend counted; the stand-in's if the clip is missing. */
    public static int at(DriverAnt ant, Moment moment);
}
```

**Asked of the curtain session** (each with what we do until it is there):

```java
// LivingCurtain
/** The open room in its own coordinates, and which holes are open. Saved, and told to the players. */
void setRoom(float minX, float maxX, float minZ, float maxZ, boolean leftHole, boolean rightHole);
void setBrood(float share);                             // 0..1, size of the drawn heaps
// CurtainRoom
/** The bank and the tree only: no hollow, burrows, glass or lights. Returns the ground cell over the room's middle. */
static BlockPos bank(ServerLevel level, BlockPos ground, Direction front);
```

- **`setRoom`:** today the drawn ants come and go through both side walls at z = -0.5 and run back up walls 2.99 from the middle (CurtainMotion, `HOLE_Z` and `WALL` [C, read]). Our holes are at **z = -1.0**, our walls at 2.0, and at first one hole is closed. Without the change, moving ants pass through soil: ugly, harmless. Frightened ants should always climb the back wall.
- **The hanging places need no change:** all 1,000 lie within 1.02 of the middle sideways and 0.37 to front and back [measured in both files], so the whole curtain hangs in the open at 20 ants.
- **`bank`:** until then the digging session raises a plain bank with a simple tree.

---

## 6. Who owns which files

**Step 0's shared files** belong to the colony session, before and after. The others ask.

### Colony session
- `S/entity/DriverAnt.java`, `DriverAntEntity.java`, `DriverAntQueenEntity.java`
- `S/registry/SavannaEntities.java`, `S/colony/SavannaParts.java`
- `S/client/SavannaClientEvents.java`, `S/client/DriverAntsClient.java`
- `S/gametest/SavannaTests.java`
- `savanna/src/main/resources/data/antcolonies/species/dorylus.json`, and the English names file
- `S/driver/life/`: `DriverColonies`, `DriverRules`, `DriverFood`, `DriverHunt`, `DriverLife`, `DriverCurtain`, `DriverBrood`, `DriverQueenGoal`, `DriverPressGoal`, `DriverTrailGoal`, `DriverLoads`, `DriverLifeCommands`, `DriverLifeTests` (all `.java`)

### Digging session
- `S/driver/nest/`: `DriverPlan`, `DriverSite`, `DriverHome`, `DriverHeap`, `DriverDigGoal`, `DriverHaulGoal`, `DriverStep`, `SoilPile`, `SoilPileRenderer`, `DriverWindow`, `DriverShow`, `DriverNestCommands`, `DriverNestTests` (all `.java`)
- `savanna/src/main/resources/data/antcolonies/tags/block/driver_nest_soil.json`

### Animation session
- `S/driver/DriverClips.java`
- `tools/driver_ant_clips.py`, new `tools/driver_ants_*.py` (not the curtain's `driver_ants_curtain*`)
- `savanna/src/main/resources/assets/antcolonies/animations/entity/driver_ant_*.animation.json`
- `docs/plans/driver-ants-game/clips.md`

**The two curtain sessions** keep `S/curtain/`, `S/client/curtain/`, `CurtainBlocks`, `CurtainCommands`, `curtain.json`, the shaders and their tools. They have small edits in `DriverAntEntity`, `SavannaEntities` and `DriverAntsClient`: these go in before step 0.

**Nobody touches** `Nest.java`, `DigGoal.java`, `Mound.java`, `RaidDefence.java`, or anything of the termites and the Matabele. **No framework file has to change.**

---

## 7. Commands

| Command | Does | Session |
|---|---|---|
| `/antcolonies driver show` | **the one for the morning:** on any flat ground, bank, tree, full nest, window, 150 ants, brood, curtain | digging |
| `/antcolonies driver nest 20\|70\|110\|150` | cuts that nest under the nearest tree, no ants | digging |
| `/antcolonies driver window` | trench, clear glass at the front, hidden light | digging |
| `/antcolonies driver hurry` | finishes the job in work | digging |
| `/antcolonies driver colony [70\|110\|150]` | 20 arrive and dig; with a number the nest is cut and lived in | colony |
| `/antcolonies driver add <n>` | more ants, so the next digging starts | colony |
| `/antcolonies driver real <n>` | how many are real | colony |
| `/antcolonies driver look` | job, piles, food, who is out, who is stuck, in words | colony |

`/time set 10900` starts a hunt a few seconds later.

**`show` is needed:** a flat world has three blocks of soil and the room's floor is five down.

**The window and the growth:**
- Clear glass stands at z = 2 always. Columns of z = 1 not dug yet are glass as well, so that one can look in at 20 ants.
- `DriverHome` saves what soil was there and puts it back when that column's turn to be dug starts. Glass cannot be dug (CubeDig.java:138-140) [read], so without this the growth stops in the very view made for it.
- Lights only in upper cells: a light block is not air and would close a floor cell (Nest.java:800) [read].
- Glass does not block the "can a player see it" look (`TransparentBlock` has no visual shape; I know this from Minecraft, I did not test it). So nobody appears or vanishes in the room while the player watches it. That is wanted.

---

## 8. Steps, and what can be seen after each

**Before step 0:** the joining session commits its open tunnel files (`TunnelWalk.java`, `TunnelCrowd.java`) and pushes `driver-ants-joined`; the curtain session pushes, and its work is merged in. Merge into `driver-ants-joined` after every step.

| Step | Who | What | What can be seen |
|---|---|---|---|
| 0 | colony | the skeleton: every class above with safe empty answers, all shared lines, membership, `dorylus.json` with `"parts": ["driver_home", "driver_food", "driver_hunt", "driver_life"]` | `driver colony` puts down a queen and 20 members; the game saves and loads |
| 1 | digging | `DriverPlan` (sums, can start at once), `cutNow`, niches, `nest`, `window` | the empty sculpted nest behind glass, and four seeds that differ |
| 2 | digging, colony | walk a queen down the slope | **stop and look.** If she looks bad over the top or the foot, try a slope half as steep before going on |
| 3 | both | `show`: queen, eggs, grubs, nurses, curtain | **already worth waking up to** |
| 4 | digging | three ants dig one slope and one cell | the swipe, side step, crumbs, pile, load. Compare with the approved film |
| 5 | both | the whole start | they arrive, dig, she walks in, the curtain fills. **First real milestone** |
| 6 | colony | the trail, then the hunt with food | dusk: out of the holes, one trail, crumbs laid down at the grubs |
| 7 | both | growth at 70, 110, 150; leaving and coming back | the second hole opens; two columns at a time |
| 8 | animation | new clips as they are ready | they replace their stand-ins by themselves |

- The hunt comes before the growth: the user asked for it by name.
- **If time runs out**, any step from 3 on is a sound place to stop.
- **The animation session waits for nobody.** In this order: `dig_down` (the swipe at the ground, for the slope; stand-in `dig`), `pick_up` (a crumb, under 1 second; `pull`), `press` (round the queen; `idle`). Then stop and ask. `Clips.ticks` gives 0 for a clip that is missing (Clips.java:197) [report].

---

## 9. Tests

Two narrow categories, `driver_nest` and `driver_life`. Tests run with a high `pace`.

**`driver_nest`**
1. 20 ants dig the start room and the queen lies in it.
2. Save and load in the middle of a block, with a pile and a loaded carrier: it goes on.
3. The player is away from before the room is done: on return it is dug, she lives and lies in her place, the count is right. (Swaps and away life are off on the test server and must be switched on.)
4. Stone in the slope, a stone and a torch in room cells: nobody stuck, she is still home and still lays.
5. From 69 to 70 with the window in: the second hole opens and the fourth column is dug. Then to 110: a glass column is dug.

**`driver_life`**
1. She lays an egg herself, and it becomes a worker.
2. One hunt: all home by morning, food went up.
3. A load in the middle of a hunt: everybody comes home, nobody lost.
4. A hole blocked during the hunt: it ends, nobody lost.
5. The curtain: one for one nest after save and load, gone when the colony ends.

---

## 10. What was taken from the critics, and what was not

**Taken:** the torch; the soil kept behind the window; `layInStream`; the door cell named; no heap on the queen; ramps in `cells`; `mayDig` by build; the rescue at the mouth; the centre fixed; the base first. The sculpted shape at once; `show`; one two-way trail through both holes; brood beside her; the crumb laid down; no hunt before the home, and an earlier start; the side step; under the trunk; 80 real; a thin curtain first; four stages; finishing on return instead of a clock; no mid-hunt saving; no guards.

**Not taken, with the reason:**
- *"Leave her two cells out of the nursery."* Then one cell is left at the start. Moving the brood aside keeps all three.
- *"Set `max_young` to the free cells of the stage."* It is one fixed number in the species file. It also is not needed: an egg without a place still hatches where it lies in a nursery cell (AntEggEntity.java:110-113) [read].
- *"They cannot push each other off."* Half right: Minecraft's pushing is off, but the ants' own legs shuffle standing ants apart (AntNavigator.java:1928-2003) [read]. So the digger needs `closedIn`, section 3.2.
- *"Cut most of `setOpen`."* Right for hanging, but the moving ants still need walls and holes. One `setRoom` replaces it.
- *"Hunger off every second"* and *"5 ticks of waiting between swipes"* from the first plan are gone too.

---

## 11. Left out for now (not for ever)

Small tunnels, larder, real prey and fights, biting the player, guards, real ants in the curtain, joining and leaving the curtain as a real ant, pupa stage, workers' hunger, moving house, nests that appear by themselves in new land, drawn-only ants on the trail (cheap: 3,000 took 2.5 ms in one run), clips `search`, `settle`, queen being fed, mounds of brood that are real.

---

## 12. Traps in the code

| Trap | Where |
|---|---|
| Every cell in `wayIn` and `room` must be open, or there is no home | Nest.java:411-423 |
| "Dug out" is only air, a seed pile or a ramp; unloaded counts as not dug | Nest.java:795-801 |
| `settle` replaces the whole list | Nest.java:129-142 |
| Whole soil in a settled room's `cells` is dug away by the numbers, also beside a player | Nest.java:215-217, 337-350; BuildLife.java:124-131, 187-189, 463-471 |
| Queen home: within 2.5 sideways of the room's centre block, under 1.5 up or down | QueenCare.java:105-110 |
| `nurseFood()` is null without the food part; the feeding goals do not ask | Colony.java:416; FeedQueenGoal.java:74; FeedLarvaGoal.java:87 |
| A species with a colony needs a row in `SpeciesBodies` | SpeciesBodies.java, `of` |
| A part listed but not signed up stops the species files from loading | ColonyParts.java:204-227 |
| Two parts on one tick place stop the game. Near 140, 145, 150, 155 and away 88, 89 are free today | ColonyPart.java:230-244 |
| Ants come out of the numbers only into room cells with a whole floor, out of sight | Population.java:680-693 |
| The queen missing for 5 minutes in loaded land counts as dead | Colony.java:685-715 |
| Colony ants of two species are foes | Fights.java:55-70 |
| A new walk clears `closedIn` | AntNavigator.java:499 |
| `CutSoils.put` is private: soil by cubes cannot be put back. So the heap is `SpoilBlock` | CutSoils.java:118 |
| A carrier that becomes a number loses its load unless the load's row has `foldsAs`; give the crumb one | LoadKind.java, `foldsAs`; AwayLife.java:475-481 |
| `hurt` starts a flinch by `act`, which cuts a dig clip short: check `isActing` and the clip's name before the cubes go | DriverAnt.java:91-105, 114-121 |
| `setAnts` in a new curtain: set it to 0 before the entity is added, it starts at 1,000 | LivingCurtain, first fields [C] |
| The curtain takes fright if a roof block, or a block of row z = 2, is gone. Put glass and soil there in one change, never air between | LivingCurtain `watchRoom` [C] |
| A part's load must never throw: a colony that cannot be read stops | ColonyManager.java:279-283 [report] |

---

## 13. Doubts still open

1. **The queen, 1.4 blocks long, over the top and foot of a slope of 45 degrees.** Nobody has seen it. Step 2 is there for this.
2. **`DriverStep` in a half-dug block:** by the code nothing should fight it, but it is not tried. Nor that she always walks out of there in the real game; that was tried only on pretend ground.
3. **Niches two cubes deep** may be places an ant gets into and not out of. The offline check decides.
4. **`follow` for 60 ants in both directions** in a slope one block wide. If they clog, fewer hunters or one more joining cell.
5. **What 120 real ants and the curtain cost together**, with the user's Sodium and shader pack. Not measured.
6. **20 minutes of digging** is a sum. `pace` puts it right.
7. **QUEEN and NURSERY over the same cells:** I found nothing against it, but nobody has run it.
8. **How much of the swipe can be seen** on an ant 2 to 6 pixels long, and how many crumbs the game can draw.
9. **A tree that dies or is felled** over the nest: the nest stays as it is.
10. **Does the shared egg and grub drawing fit?** The shared grub drawing takes a texture and a size (AntLarvaRenderer.java:38), not Astra's grub model. Good enough at first (guess); the drawn heaps carry the look.
11. **Names in the curtain's code may change** before it is merged: only `DriverCurtain` may use them.

**For the user in the morning:** how many ants shall be real, and whether real ants shall hang in the curtain.

## 14. What came out differently (colony session, 23 December)

- **At her side.** The clips fit from 0.38 to 0.74 behind the queen's middle, on both sides, so the eight places are there and not at her head. An ant walks the last 0.7 block by her own steps, turns square to the queen, and plays `press_feel`, then `press`; `press_clean` after an egg, `press_foot` when a sister pushes in on her left. Soldiers never press.
- **Passing with a load.** Loaded: `pass_loaded`. Meeting a loaded one: `pass_smell`. Else `greet_pass`.
- **A queen whose workers are all gone** dies after 1,200 seconds; a colony without its queen keeps its curtain until its last ant is gone.
- **Before the room is ready** nobody goes farther than 5 blocks from the waiting place.
- **Eggs** are drawn at a fifth of the shared size: `SpeciesBodies.eggs(species, size)`. Every other species keeps its own.
- **Where the queen waits.** Outside her first hole, not behind the tree as in 2.5: behind it the heap buried her and no way led to the hole. So the colony's middle lies two blocks out from the mouth. The heap keeps off that place.
- **Before the room is dug** no ant looks for a way inside: those searches could only fail, and cost the most of all her thinking.
- **The curtain begins empty** and fills once the queen lies in her place. Its file (a third of a second to read) is read beside the game, not in it.
- **The curtain knows its room**: once a second it is told how far the room is dug and which holes are open (`LivingCurtain.setRoom`, from `DriverHome.openRoom` and `holeOpen`), as one box; a front row half dug counts as dug.
- **At dusk** about 108 of the 120 real ants of a big colony go out on one trail, and the curtain thins.
- **In real savanna** (`./gradlew runFilm -PfilmScene=<scene> -PfilmLand=20261223`, a normal world of that seed): of 25 spots, 56 blocks apart, 2 took a nest at once; 16 had no tree on soil within 16 blocks; 7 lay too near another colony. A spot beside a tree and away from the mounds takes one. Under a wild tree at -1910 71 -2146 all of it ran by itself: walking in, digging, the queen lying down, the hunt at dusk.
- **What it costs.** On test ground the whole server took 2 to 3 of a tick's 50 milliseconds with 80 real ants on a raid, 2.5 to 3.5 with 120 (more in the first two minutes, as the game warms up). The frame rate with 120 is not measured.
- **Naps.** With nothing to do she folds her feelers and sinks down (`doze`), one in eight of the real ants at most; dusk wakes them all, a bump some. A soldier turns her head to who goes by (`notice`). Not played yet: turning an egg, feeding a grub mouth to mouth, cleaning a sister, waking a sister on purpose.
- **Leaving and coming back** was filmed by day and in the middle of the hunt: the same ants, curtain and trail stood there again.
- **A camera inside a solid block** sees no curtain: it is not drawn when soil hides it from the eye.
- **Known, open:** a flooded room drowns them; at most 120 of the ants are real, so the hunting column is thinner than a real one.
- **Food.** She walks up to the edge of the grubs' heap, faces it and lays down a small bit of prey (a `SoilPile` of size 0.006: a digger's heap was as big as a soldier). Where the grubs are drawn stands in `client/curtain/BroodHeap`; `DriverTrailGoal` holds the same place: change both.
- **The film** `Blockbench/Driver-ant-films/films/nest_in_game.mp4`: scenes `tools/film/driver_nest_wild`, `_start` and `_life`, joined by `python tools/driver_nest_film.py`.

## 15. What came out differently (digging session, 23 December)

- **The heap** is made of real cubes of the soil that was dug (`CutSoils.lay`), not of `SpoilBlock` layers: as many cubes as came out. It lies only on soil and sand, never on a path, a floor or a roof. It runs out thin towards the ground (`DriverHeap`), grows up to 3 cubes higher when it is full, goes round flowers and torches, and keeps off the slopes, the queen's waiting place and her whole way to the hole: loose soil is a wall to her.
- **Where the queen waits** is always a place from which a real route leads to the hole (up to 20 are asked), the ones outside her first hole first. If she has found no way in for a minute after the room is ready, she is set down at the mouth (`letTheQueenIn`).
- **At the wall** (3.1) a digger stands right before the soil and goes in under it: the foot is a cube or two ahead of what hangs above, and that comes down as she goes on (`DriverFace`). Digging the whole front layer from the foot up looked wrong: she struck at the air under what was left.
- **What is seen of it** (`SoilPile`, `DriverSwipe`, `SwipeBits`; drawn by `WallLook`, `BitDrawer`): **the very soil of the block.** Three ticks before her first stroke the cubes leave the block; from the picture on in which a player's game says so, each is drawn as 8 bits of 2 pixels in exactly its place, with the look the wall had there, so the land may take its time to be drawn anew (once a swipe) and nothing shows. Stroke by stroke bits come loose where the foot strikes, now and then a lump that hung a stroke longer; they drop at her feet, are swept back past her and come to lie, whole, each at a place of its own: **what breaks out is what lies there**, 8 little blocks for every cube, on the pixel grid, in low uneven steps along the wall on her own side, the middle of the way mostly free (`LyingSoil`: the server says where each lies, a map of it is printed by `LyingSoilTest`). There they stay for good: nothing moves on with her, only what loses its ground drops, and a carrier's load goes from the top. Not solid: ants walk through it. If she stops, what is loose crumbles down (`DATA_STOPPED`). On the server all of it is dug at the swap; the slope trodden smooth and the last ragged edges wait for the stroke at which the soil gives (`DriverHome.settles`), also when she is called away or the game was saved in between. Who comes near in the middle of a swipe sees the hole and the next swipe. The strokes' times stand in `DriverSwipe`: change a `dig` clip's beat there too. The pile that is counted, and that the carriers come for, still goes on with her while it is small (`pileBehind`); only the soil one sees stays.
- **The roof** is vaulted: soil stays under its edges (`vault`), hardly any at the front, or it hides the curtain. The floor stays whole. The first room is about 1,000 cubes, the whole nest about 2,000.
- **Scooping** (`DriverScoop`, `DriverHaulGoal`): up to three at one pile. Each looks for a place of her own with soil before her and none under her. With each hug of `load` a fifth of her load leaves the soil nearest to her; the little blocks roll to her and a clump grows between her feet. A soldier has no `load`: she bites a lump out with `pick_up`. **What is in her arms still counts as lying on the pile until she lifts it**, so whoever is called away, dies or is saved in between changes nothing in the sums; it lies there again. The clump on the ground is drawn just as big as the load then is in her jaws (`DriverScoop.drawn`), and she only stands where the ground goes on under it.
- **Who comes:** a small one that is within 2.5 blocks of it, one at a time, as soon as there is a load of 6; all the others when a digger calls, when more than 24 cubes lie there, or when a pile is left over. **The call:** 12 cubes or more lie behind a digger that nobody comes for: she stops, rears up and waves (`call`), and at `heard` the nearest idle ants within 16 blocks set out, small ones rather than big ones, soldiers last, a third quicker than usual. If nobody can, she carries a load herself as before. Not again for 15 seconds. Small ones ask for a place at the wall four times more seldom than the others, so that they are free to clear away. All numbers are picks. Measured once each in the same place: 27.4 cubes in 1000 ticks, 28.6 before there was scooping; the difference may be chance.
- **Loads** are kept by the home (soil and count) and saved: when a carrier dies or becomes a number, her soil comes to the heap all the same.
- **Mending:** a broken slope is trodden up again and a hole right under a slope or the floor is stopped up. Soil put on the cell they dig from comes loose after ten seconds.
- **Caught ants:** whoever stands in the nest on no floor walks out by herself; only if the legs know no way is she set on the floor.
- **On a slope** a broad body rests with its hitbox on the highest step, so it hung in the air and jerked. `settlesOnSlopes` draws the driver queen on the slope itself; the termite queen and the others still have the old look.
- **The load in the jaws** is drawn a head too far ahead for every other insect (`CarriedLoadLayer.toBone`, the mistake of BUGS 78 once more). Put right for the driver ants only, because nothing of the termites may change now.
- **Commands:** `driver show [ants] [seed] [empty]`, 0 ants: twenty arrive and dig; `driver digging` tells how far they are; `driver point` names a digger, a carrier and one who scoops for the film camera.
- **The film:** scenes `tools/film/driver_nest_final` and `driver_nest_lived`, joined by `tools/burst_film.py` (`driver_nest_carry`: the carriers; `driver_nest_beside`: digging down, and digging beside the queen). How long the digging takes: `tools/film/driver_nest_time`.
- **How long it takes:** the first room, with its slope, took 20 ants 23 to 24 minutes of play (three unhurried runs on the show's bank, looked at once a minute); the slope is about half of that. The last loads reach the heap about three minutes later. When exactly the queen lies in her place was not measured, only that she did by minute 30. The later stages were tested (20 ants grown past 110) but not timed.
- **Is all the soil on the heap?** One unhurried run ended with 1,030 cubes on the heap for 1,003 dug. **The cause was not found**: the next run, with every load written down and the code still the same, came out even. Since then a load is taken off the list as it is let go, and only what the list says comes to the heap; every full run after that was even too (1,003 of 1,003). That closes one way it could happen, it does not prove that it was the way. `/antcolonies driver digging` shows both numbers.
- **Digging down** (`dig_down`, the last part of each piece of a slope): what fell from the wall lay just where she steps back to, so she stood in her own pile. Now she shoves it back behind the pit when she starts (`pileBehind`), and what comes out goes there too (`DriverFace.behind`). **Tried and thrown out:** letting her wait until that pile was carried off. A carrier far off may never come, and in the test of the growing nest the digging then stood still for good. Digging must never wait for a carrier.
- **Beside the queen:** when the middle front columns are dug (110 and 150 ants), a pile stops short of her and the one who loads stands at its side (`DriverFace.loading`). On their way there they may still walk through her edge.
- **Hurt while at work:** she leaves her flinch to play out.
- **Not done: a first slope blocked for good.** If a player puts stone or lets water into the first slope before the room is ready, they wait until it is gone; the other hole does not become the first (3.5). Sites are only taken where all of it is soil, so it does not happen by itself.
- **Carriers who do not arrive:** 41 of 184 walks to a pile were given up, now 6 of 140 (one measured half hour each). Three causes, all mended: the pile was promised for 30 seconds and the way from the heap takes longer (now it stays hers as long as she walks); two dug the next column from a doorway still half full of soil, where nobody else gets through (a piece is begun only from a cell that is wholly dug, `within`); and an ant fenced in by the show tree's roots asked again and again (after three times, when others have a way, she is set at the hole while nobody looks). That run had its first room ready at minute 25, a minute later than the ones before; one run, so it may be chance. The three walks left over end before a pile in the corner of the room whose side she cannot step to.
- **The show commands look first** (`ShowPlace`, `driver show` and `curtain room`): the height comes from the ground under the player, or from the bank that stands there already. They refuse, and name the place, where a container, anything on the list `plainly_built` or another species' colony within 13 blocks of the cleared ground is; only then an older driver ant colony within 24 blocks ends, and the chat says so. The bank brings all the soil the nest needs, so where it may stand the nest fits (tested with 60 seeds). The list knows no torches, lanterns, stone or gravel: a player's house of nothing but those would not be seen.
- **Out of the numbers** ants come at the foot of the open slopes, behind the room's side wall (the framework's socket `WAYS_IN`), where no player sees them. Eggs and grubs held as numbers still wait until nobody looks in.
- **Slopes are mended** only in stages they have begun, only in empty air, and with no player within four blocks. So with a player standing at a broken first slope the room is not ready until he steps back.
- **Known, open:** the heap slides over the digger for a moment when she shoves it back; two ants with loads still walk through one another; the heap has a few steps as high as a block; a room dug for 20 shows straight edges where the undug columns stand.
