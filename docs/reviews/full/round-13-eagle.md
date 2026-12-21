# Round 13: the martial eagle (reading round, 2026-12-01)

**Why:** the user, 2026-12-01: "could you have 3 subagents do a code review of the eagle and its behaviours in game".
The eagle (2026-11-29 to 30) is the newest big system and came after the twelve rounds of `docs/plans/code-review.md`.

**What was read:** three readers at once, each in its own lane, read-only (no code changed, nothing built or run):

1. **The flight and the hunt:** `animal/EagleFlight`, `animal/MartialEagleEntity`, `animal/EagleMind`'s phase machine,
   flying and hunting parts, the framework's `Duets` as the eagle uses it (`eagle_snatch`), the hare's side
   (`ScrubHareEntity`, `ScrubHareGoals`), `client/MartialEagleRenderer` and `MartialEagleModel`.
2. **The nest's life:** `EagleMind`'s nest and building parts, `animal/NestLane`, `animal/MartialEagleChickEntity`, the
   blocks `EagleNestBlock`, `EagleEggBlock`, `EagleStickBlock`, `tree/GroundSticks` and its use in `tree/Forest`.
3. **The eagle in the world over a long game:** `worldgen/EagleHomes`, `worldgen/EagleNests`, their hooks in
   `GiantTreePiece` and `TreePlacer`, saving and loading, unloaded land, the tree changing under the eagle, the cost per
   tick, and the tests from the game's side.

Vanilla facts were checked in the NeoForge 21.1.256 sources jar. **Claude checked every grade A finding and the B
findings marked "checked" against the code itself;** the rest stand as the readers traced them. Where two readers found
the same fault it is one finding here.

**How to read a finding:** as round 9: a number kept for good (`R13-3`), what is wrong, what the player sees, where,
the proof, the fix proposed, and a rating: **A** breaks play, **B** looks or plays wrong, or will cost us when
building on it, **C** small, rare or a tidy-up. **Proven** means the path was walked line by line; **likely** means one
link needs the running game (the finding says which). Line numbers are those of `claude/guineafowl-eyes-feet`
(787c0f29). Paths are under `savanna/src/main/java/com/antcolonies/savanna/` unless they say otherwise.

29 findings: 4 A, 11 B, 14 C. Known bugs seen again and not counted: BUGS 513 (a death in the air), BUGS 522 (the skid
landing on open ground; R13-13 makes it common).

## Re-check against today's code (2026-12-02)

**Why:** the user, 2026-12-02: "could you check its findings against the code and also that code review was before I
added the new trees ... I dont know if there was new code added after the review for the eagles but check for that as
well". Claude read the eagle's code again on `claude/rock-python` (`0ecff585`), every finding against it.

**What came after the reading** (the readers read `787c0f29`; no other branch, Neon's included, holds newer eagle code):
1. **Step 6, the chick's food** (`b33ef709`, written while the review was being read): he carries a hare home in his
   talons (`LOAD_HARE`, `MartialEagleEntity.carry`, `holdPrey`), she gets off the nest for him and feeds the chick
   (`EagleMind.makeRoom`, `feedChick`), and a bird coming home waits while its mate is on the nest or in its way in
   (`laneBusy`, `waitsForDelivery`). `cd5b7c30` then took out two failed tries at BUGS 539 (a comment left).
2. **The new acacias** (steps 3 to 8, `43acd8e5` to `85403845`): the eagle taught the new blocks (`EagleMind.wood`,
   `leaves`: a bare limb block is wood, a limb in leaves is leaves; `spot`: it stands on the middle of a limb block's
   highest cube; limb blocks are solid in the height maps, so its perches are found on them, `NewAcaciaTests`; the nest
   finder flies through what has no collision); sticks drop only from the new acacias (`GroundSticks.drops`); eagles and
   nests only at big trees still standing (R13-13's first half).
3. **Quiet savannas** (`ad4afcc9`): their trees get no eagles (`BigSavanna.livesInLand`).

**What it found.** R13-7 is fixed (by step 6); R13-13 stays half fixed; the other 27 are still in the code as the
readers wrote them, all four grade A included (only the line numbers moved; the status lines give today's). Two are
wider now: R13-2 (her waiting off the nest for his hare falls into the same loop) and R13-20 (the chick's hare is lost on
a reload too). Step 6 brings three new small ones, R13-30 to R13-32 (now 32 findings: 4 A, 11 B, 17 C). The new trees
bring no new eagle fault; what they change is noted under R13-3, R13-5, R13-15, R13-25 and R13-26. A finding with no
line dated 2026-12-02 was checked and is unchanged.

**Not tested either** (on top of "Gaps in the tests" below): a hare carried home or lying on the nest across a save; a
nest tree grown on day by day (the new acacias grow a day at a time; only leaves are kept out of the nest's bowl,
`TreePlacer`'s `EagleNests.inBowl` check, and nothing keeps its way in clear farther out); the male waiting far off his
nest with a hare (R13-30).

---

## Grade A

### R13-1 (A, proven, checked): no pair laid with new land knows its mate, so none ever lays an egg

**In play (2026-12-01):** A. In new land a nest pair never lays an egg: a nest laid with an egg or a chick plays that one
brood and then stays empty for good; both birds fetch for the same build step and land on the nest on top of each other.

**What is wrong.** `EagleHomes.eagle` adds each eagle to the world (`level.addFreshEntity`) before the pair is joined.
In world making that level is a `WorldGenRegion`, whose `addFreshEntity` hands the eagle to `ProtoChunk.addEntity`, and
that saves the eagle to NBT on the spot. The lines after it, `male.pairWith(female)` and both `life().bred()`, change
Java objects that are thrown away.

**Where.** `worldgen/EagleHomes.java:50-58` (the pairing), `:77` (the add). Vanilla `WorldGenRegion.addFreshEntity`
(sources line 319-325), `ProtoChunk.addEntity(Entity)` (`entity.save(tag)`).

**The proof.** With no mate saved: `wantsToLay` needs `mate != null` (`animal/EagleMind.java:1629`), her relining is
wanted only with a mate (`:543`), the mate's claim (`mateClaim`) is always 0 so both claim the same step, and
`mateOnNest` (`:829`) is always false. The tests pair live eagles in a `ServerLevel` (`gametest/EagleNestTests`) and
no test runs `EagleHomes.lay`, so none caught it.

**Fix proposed.** Make both eagles, pair them and set `bred()`, then add both: split `eagle()` into a make step and an
add step. A test that runs `EagleHomes.lay` through a real world-making region (or saves and loads a laid pair) and
checks each names the other.

**Status (2026-12-03, `claude/eagle-review-fix-a`): fixed** as proposed: `EagleHomes.lay` makes both eagles, pairs
them and sets `bred()`, then hands both to the land (`eagle()` only makes one now). Test
`newLandPairsAreSavedKnowingTheirMate` (`EagleNestTests`): each laid eagle saved as it is handed over (as
`ProtoChunk.addEntity` does, through `EagleHomes.layForTests`) and loaded again names the other, and has bred exactly
when its nest holds an egg or a chick. Only new land laid from now on: pairs already saved in a world stay mateless.

### R13-2 (A, proven, checked): an eagle that loses its nest while carrying a stick keeps it for good and never hunts again

**In play (2026-12-01):** A. An eagle flies round its tree for ever with a stick or tuft in its beak: lands on the
ground, stands, takes off, lands again; it never perches, never hunts and never builds.

**What is wrong.** A load is only ever let go on the nest (`addLoad`, `EagleMind.java:792`) or in the wait by the
nest (`:1709`, inside `homeToNest`, which needs a nest). With the nest gone, `sitOn()` (`:1588`) gives null, so
`goingHome` flies to `groundSpot()` (`:1466`), `landing()` sends it to `ground()` (`:1516-1521`), it takes off after
its spell, and `climbing()` (`:948-950`) sends it home again because it still carries the load. `canHunt()` needs no
load (`:1149-1150`).

**Triggers.** The nest broken and not to be built again (`refreshBuild` `:519-521`, `perched` `:242-244`); its way in
found closed (`goingHome` `:1456-1459`, and R13-3); a block put over the nest (it cannot stand there, so `ground()`).

**Fix proposed.** One rule: with no nest, a carried load falls (`setLoad(LOAD_NONE)` and `endTrip()`), in `landing()`'s
ground branch and in `climbing()`'s load branch. It covers every way a nest is lost.

**In play (2026-12-02):** A. An eagle flies round its tree for ever with a stick or tuft in its beak, or (since step 6)
the female who got off her nest for his hare: lands on the ground, stands, takes off, lands again; never perches, hunts
or builds.

**Status (2026-12-02, re-check): open, and wider since step 6.** Unchanged for a stick or tuft (`EagleMind.java:1583-1588`,
`:982-984`, `:1183-1184`). A hare in his talons does not trap him (his landing lets it go, `:1575-1577`), but with no
nest it hangs 2 s where he let go and then puffs away (`dropHare` returns with it still held, `:1708-1711`), and R13-8
then snaps him from the ground up to his crown perch. New way into the same loop: she takes off to make room for his
hare (`makingRoom`, `:1756`), `makingRoom` sends her home (`:982`) and only perching clears it (`:230`); if she cannot land
on her nest (its block broken, or the nest given up by R13-3 while she waits), she lands on the ground and takes off
again for good. **Fix proposed now, one rule for both:** landing anywhere but where its errand meant (`landing()`'s
ground branch), the errand ends: its load falls (a hare let fall), its trip ends, `makingRoom` and `delivered` cleared.

**Status (2026-12-03, `claude/eagle-review-fix-a`): fixed** as proposed: `landing()`'s ground branch calls
`EagleMind.endErrand` (a carried hare let fall, the load gone, the trip ended, `makingRoom` and `delivered` cleared),
and `dropHare` lets the hare fall (`letFall`) when he is not landing on his nest, so it no longer hangs 2 s. Test
`aLoadFallsWhenItsNestIsLost` (`EagleNestTests`): the pair builds; the nest's place is filled with stone as one of them
flies home with a stick; its stick falls, both give the place up and carry nothing again. Not tested: her
`makingRoom` way into it (the same branch ends it).

### R13-3 (A, likely, checked): the nest is given up for good when its way in is judged while part of that land is not loaded

**In play (2026-12-01):** A. A pair stops breeding for good and leaves its egg or chick; a young eagle at home never
leaves and grows into an adult with no nest; with a load in its beak R13-2 follows.

**What is wrong.** `lane()` counts every cell in unloaded land as solid and as having no sky over it
(`EagleMind.java:1686`, `:1691`). `goingHome` works the lane out on its first tick (`nestLane()`, `:1651-1662`), where
the eagle turned for home, which can be 64 blocks or more from the nest (a carrying eagle, a young eagle at home; `sitOn()`
`:1588` never asks if the nest is loaded on those paths). No lane found: `e.nest = null` (`:1458`). `rebuildable()`
(`:575`, through `refreshBuild` `:520`) does the same, checking only the nest's own cell. An eagle that ticks has only
about 2 chunks of loaded land round it for sure; its nest's lane reads up to about 38 blocks round the nest. `nest` is
never set again in play (only by world making and `fledge`), so the loss is for good.

**Likely, because** it needs the nest's land unloaded while the eagle ticks (view distance equal to simulation
distance, the default, makes it possible). **Related (likely):** new land's lanes are checked against the tree's own
blocks only (`worldgen/EagleNests.java:112-129`); a neighbouring crown or a rise can close every way in, with the same
give-up on the first trip home.

**Fix proposed.** Judge the lane only when all the land it reads is loaded (for example `level.hasChunksAt` over the
nest plus or minus 38); otherwise go to the crown perch this time and look again next time.

**Status (2026-12-02, re-check): open.** Unchanged (`EagleMind.java:1920`, `:1925`, `:1519-1523`; `rebuildable` `:592`).
Step 6 reads the lane once more, where the male kills (`huntsForChick`, `:1701`): land not loaded there only makes him
eat the hare himself, no harm; a lane lost on his way home with a hare is R13-2's hare case. The new trees: new land's
lanes are still checked against the tree's own blocks, now passing through what has no collision (hanging thorns and
wisps), as the eagle reads the world. Not measured: whether a new acacia growing a day at a time closes a nest's way
in (only leaves are kept out of the nest's bowl), which would give the nest up the same way.

**Status (2026-12-03, `claude/eagle-review-fix-a`): fixed** as proposed: the way in is judged only when all the land
it reads is loaded (`EagleMind.laneLand`, every chunk within `NestLane.REACH`, 33 blocks, of the nest). `nestLane()`
gives none and keeps nothing while part of it is not loaded; the three places that give a nest up (`goingHome`,
`refreshBuild`, `perched`) do so only when it is all loaded. Coming home with its way in not to be judged, it goes to its
perch this time (`perchThisTrip`, cleared at its next `goHome`) and looks again on its next trip home. Not tested in a
game test (the test server keeps every test's land loaded). Left: the related new-land fault (lanes checked against the
tree's own blocks only) and a new acacia growing over a way in.

### R13-4 (A, proven, checked): after `/time set`, every eagle that has eaten stops hunting for as many days as the world had run

**In play (2026-12-01):** A. After `/time set day` (or any `/time set`) eagles that had eaten stop hunting: in a world
30 days old, for 30 game days. `/time set 11000` to watch a 17:00 hunt shows none.

**What is wrong.** `canHunt` asks `e.fedDay < e.day()` (`EagleMind.java:1149`). `day()` is the level's day time over
24000 (`animal/MartialEagleEntity.java:304-306`, through `Colony.dayTimeAt`, which is `level.getDayTime()` outside
tests). Vanilla `/time set` sets the day time outright (`TimeCommand.setTime`), so the day count drops back to 0 while
the saved `FedDay` keeps the old day. The same kind of fault as R5-52; the trees already guard against it (`Forest`:
`if (t.lastDay > today)`). Found by all three readers.

**Fix proposed.** `e.fedDay != e.day()` (one comparison, no new rule). A test with `TestClock` set back.

**Status (2026-12-03, `claude/eagle-review-fix-a`): fixed** as proposed (`EagleMind.canHunt`). Checked in
`anEagleStoopsOnAGrazingHareAndTakesIt` (`MartialEagleTests`): the eagle was last fed on day 30, the clock reads day 0,
and it hunts. (`broughtDay` already asked `!=`.)

---

## Grade B

### R13-5 (B, proven, checked): when an eagle tree falls, is cut or burns, its nest and egg stay floating in the air

**In play (2026-12-01):** B. A nest (with its egg) hangs in the air where a fallen or burnt tree's fork was, and the
pair keeps using it.

**What is wrong.** `EagleNestBlock` has no `canSurvive` and no `updateShape`. The tree code takes away only blocks that
still match the tree's old shape (`worldgen/TreePlacer.java:1084-1101`, `remove` `:1109-1129`; `tree/TreeFall.java:233-243`
for the fall), and the nest is in no shape. The egg needs only a nest under it (`block/EagleEggBlock.java:101-108`).
`perchStands` takes any nest block with air over it (`EagleMind.java:1918`). The nest does not burn either.

**How often.** Umbrella thorns live 75 to 125 days and new land's have lived 60 to 95 percent of that; the tree book
counts days while the land is away, so over a long game many nest trees fall.

**Fix proposed.** A `canSurvive` for the nest (tree wood under it, `EagleMind.wood`; check that dead and charred wood
carry the tag) and `updateShape(DOWN)` turning it to air, as the egg does. The tree's own `place` uses `UPDATE_ALL`, so
the nest goes, the egg follows, and the mind's "nest gone, not rebuildable" path lets the pair go.

**Status (2026-12-02, re-check): open.** `EagleNestBlock` still has no `canSurvive` or `updateShape`. With the new
acacias a dead tree first stands as a bare snag and sheds its boughs, then falls (`TreeFall`, `AcaciaPlacer.lie`); the
nest sits at the fork, on whatever wood the nest finder found under it (`EagleNests.site`: the trunk's top or a limb
block beside it), so it floats from the fall or a cut (earlier, if a broken bough took the block under it: not
checked). Fire now chars a tree where it stands, and the nest stays (it does not burn). The fix still fits the new
trees: their dead trunk and limbs carry `tree_wood` (charring is a setting on the same blocks); `canSurvive` should read
the wood under it as the nest finder does (`EagleNests.wood`, a limb in leaves too), not `EagleMind.wood`, which calls a
leafy limb leaves.

**Status (2026-12-21): fixed**. The nest needs its tree's wood under it (`EagleNestBlock.canSurvive`, read as the nest
finder reads it: living, dead, charred, a leafy limb) and comes down as sticks, its egg with it, however the wood goes
(a fall in sight, the tree book's fall or slump, an axe). Tests `anEagleNestStandsOnItsTreesWoodAndGoesWithIt`,
`anEagleNestComesDownAsItsTreeFallsInSight` (`EagleTreeTests`). A nest already floating in a saved world comes down only
when a block beside it changes.

### R13-6 (B, proven, checked): both eagles of a pair perch on the very same block, drawn inside each other

**In play (2026-12-01):** B. Whenever she is not keeping the nest (no egg, chick or laying due) and every night, the
pair stands on the crown as one merged eagle.

**What is wrong.** `EagleHomes` gives both the same home (the tree's foot) and no perch; each finds its perch with
`findPerch(level, home(), PERCH_REACH)` (`EagleMind.java:1449-1451`), which always gives the same best block for the
same home (`:1929-1967`), and both stand on its top's middle (`spot`, `:1881`). Nothing sets one aside, and a perched
eagle (no gravity) is not pushed.

**Fix proposed.** An eagle's perch search skips blocks within 2 of its mate's perch.

**Status (2026-12-21): fixed as proposed** (`EagleMind.lookForPerch`, `findPerch`'s `taken`): 2.2 blocks apart in a
measured night; a pair saved on one perch parts on his next trip home. Only a tree with a single perch is still shared.

### R13-7 (B, proven): both birds of a pair land on the same spot on the nest

**In play (2026-12-01):** B. While a nest is built, now and then the second bird lands right inside the first on the
nest and they stand merged through the placing clip.

**What is wrong.** The wait for a mate on the nest (`homeToNest`, `EagleMind.java:1703-1714`) is asked only before the
flight to the line-up point is planned; a flight under way goes on to `glideIn` (`:1434-1435`, `:1832-1847`), which
lands without asking. A mate still landing does not count (`mateOnNest` `:829-832` needs `PERCHED`), and arrivals with
no load (her down at step 26) never wait. Both stand on `standOn(nest)` (`:1858-1864`), the same spot.

**Fix proposed.** In `glideIn` (or before the last leg's landing), if the mate is perched on or landing at the nest,
do not come in: back to the circling wait.

**Status (2026-12-02, re-check): fixed by step 6 (`b33ef709`, written while the review was read):** every bird coming
home to the nest waits while its mate is on it or in its way in (`EagleMind.laneBusy`, `:1729-1737`: perched there,
flying out along the lane, gliding in, or landing there), load or none, and asks again at the glide in (`glideIn`,
`:2078`); one with no hare lets a hare carrier in first (`waitsForDelivery`). Left: the waiting circle is where BUGS 539
shows (it can steer through the trunk), so that is seen more often now.

### R13-8 (B, proven, checked): the eagle snaps between its crown perch and its nest at the end of a landing

**In play (2026-12-01):** B. An eagle landing on the crown jumps several blocks down into its nest at touchdown (or
from the nest up to the crown).

**What is wrong.** `landing()` asks `sitOn()` again when the landing ends (`EagleMind.java:1516-1518`) and `perch()`
stores that (`:227`), not the block it flew to; `perched()` then puts it on that block (`:258`). `sitOn()` can change
mid-flight: at 18:30 she stops wanting to lay (`wantsToLay` needs `!roosting()`, `:1620`); the male's top-up ends
(`:1629`); her mate places step 26 so her down is due; the egg breaks or hatches.

**Fix proposed.** Remember the block the landing was planned onto (set in `flyTo` and `glideIn`) and perch on that;
the rule at `:254` ("not where it should be: take off") then flies it on properly.

**Status (2026-12-21): fixed as proposed**: `landOn`, the block the landing was planned onto, is what it perches on.

### R13-9 (B, proven, checked): a catch cut short on the ground floats up on the climb clip, with no takeoff

**In play (2026-12-01):** B. Hit the eagle (or the hare) during the 5 s catch: the eagle rises slowly off the hare on
its climbing clip from standing, with no takeoff jump. The same after a reload in the middle of a catch.

**What is wrong.** The cut branch asks `e.onGround()` (`EagleMind.java:1333`), and so does `start()` (`:208`). A duet
partner is set on its place every tick (`Placement.afterTick`), moves nowhere, and reads as in the air: BUGS 517's own
lesson, written on `Placement.onFloor` ("Ask this wherever a placed animal's footing counts"). So the ground branch
(`MANTLE` and `takeOff`, the `mantle_takeoff` clip) never runs; it gets `setNoGravity(true); climb()` with no speed and
creeps up on `fly_climb`.

**Fix proposed.** Decide by `!e.isNoGravity()` alone (the mind turns gravity on at the stage's clip tick 0, `:1316-1318`)
or by `Placement.onFloor(e)`, in both places.

**Status (2026-12-21): fixed**: `EagleMind.onFoot` (its own weight on, and `Placement.onFloor`) in both places. Checked
in `anEagleHighOverAHareComesRoundBehindItAndCatchesIt`.

### R13-10 (B, proven path): flushed by a player, it comes straight back and is flushed again, over and over

**In play (2026-12-01):** B. Standing by an eagle's tree (or flying near it in creative), the eagle lands, takes off,
lands again beside you every 15 to 30 s; worst for a female keeping her nest.

**What is wrong.** A flush (`perched()` `:288-291`, `onGround()` `:1536-1539`) or a hit (`hurt` `:1400`) calls
`takeOff` and never sets `boutUntil` (set only at `:212`, `:343`, `:1554`, by then long past). At soaring height
`soaring()` goes home at once (`e.tickCount >= boutUntil`, `:1047`; at night `climbing()` through `roosting()`, `:974`;
for her, `keepsNest()`, `:1047`), and `goingHome`/`flyTo` (`:1424-1494`) never look for a player at the landing spot.

**Fix proposed.** One check: in `goingHome`, keep circling instead of planning a landing while
`nearestTooNear(target) != null`. It covers day, night and the nest.

**Status (2026-12-21): fixed (`flyTo`)**: no landing is planned beside a player; by day it soars a while more, at night
or with a load it circles till the player is gone. Measured: 0 landings in 2.5 minutes with a player by its perch, noon
and night, and home once the player left.

### R13-11 (B, proven, checked): whether the hare hears the stoop is a dice roll, against the project's rule

**In play (2026-12-01):** B. One stoop in three misses (the hare bolts, the strike hits the ground) for no reason the
player can see.

**What is wrong.** `missed = ... e.getRandom().nextInt(MISS_ONE_IN) == 0` (`EagleMind.java:1232`) alone decides the
bolt, `stoop_strike` against the catch. The user's rule (2026-11-29): every clip plays for a real sensed reason, never
a random roll. The hunt was built the day before the rule.

**Fix proposed (my pick, inside the rule):** a reason the player can see: the hare hears a stoop that comes in off its
back by more than about 35 degrees (the stage's heading against the eagle's way in), or one still jumpy from an
earlier bolt (`jumpyUntil`). Keep the films' and tests' `hunt.miss` / `hunt.hit` tags.

**Status (2026-12-21): fixed**: no dice. The hare hears a stoop that starts more than 50 degrees off its back, or when
still jumpy; none is begun from more
than 65 off. Measured: 19 of 46 stoops caught.

### R13-12 (B, likely): flight that is not planned is blind to blocks near the ground

**In play (2026-12-01):** B. An eagle breaking off a low stoop sinks a few blocks more and can pass into the ground,
rocks or a tree; a strike under a crown's edge jumps it up onto the crown top; a takeoff from under a crown skims
through trunks or mounds (and takes suffocation hurts in logs).

**What is wrong.** BUGS 533's lesson (free flight is for open sky only) is not kept on three paths: (a) a stoop broken
off (`giveUp()` `:1303`, then `EagleFlight.steer`) changes its sink by at most `CLIMB_STEP` 0.008 a tick
(`animal/EagleFlight.java:81-82`) with no floor, from a stoop's sink of 0.2 to 0.5; (b) `striking()` clamps its height
to `groundAt` (`:1294-1296`), which reads the `MOTION_BLOCKING` heightmap where leaves count (`:1970-1977`), and only
the hare's own column is checked for sky (`:1171`); (c) `takingOff` holds `up = 0` while `underCrown()` (`:918-919`)
and `climbing` steers level until clear (`:958-960`).

**Likely, because** how often depends on the land round the hunt and the tree.

**Fix proposed.** Keep near-ground legs planned and checked, as round the nest. (a) Simplest: a stoop that loses its
hare finishes as a miss (its planned curve is already known clear) and then strikes. (b) The floor is the first block
with collision at or under its feet, never the heightmap top. (c) A planned climb out, as `planClimbOut` does at the
nest.

**Status (2026-12-21): fixed at the root**: free flight looks 45 ticks ahead and goes round or over what is in its way
(`EagleFlight.steer`); a stoop that loses its hare under 8 blocks up is flown to its (clear) end as a miss; the strike's
floor is what is under its feet; a takeoff goes the nearest clear way (`clearWay`). It clears BUGS 539 and 682 too.

### R13-13 (B, proven path, checked): an eagle never leaves its tree, so once the tree is down it lives on the ground

**In play (2026-12-01):** B. An eagle whose tree has fallen (R13-5), and from day one an eagle laid at a fallen tree or
a dead baobab heap, roosts every night on open ground beside a log (and BUGS 522's skid shows every evening).

**What is wrong.** `home` is fixed at the tree's foot and never picked again (`EagleMind.java:1869-1878`); a lost perch
is looked for only within 12 blocks of it (`:1449-1451`); with none it lands at `groundSpot` and roosts there
(`:1541-1543`). World making lays eagles at every big tree stage, lying ones too: `GiantTreePiece.java:179-180` calls
`EagleHomes.lay` for all but fallen young trees, and `EagleHomes.lay` has no stage check (`:42-48`).

**Fix proposed.** Lay eagles only at standing big trees (in `GiantTreePiece`, the tree not lying). When
`findPerch(home, 12)` finds nothing, look once with the egg eagle's rule (`TREE_LOOK` 32, round where it is) and move
`home` there. How far a homeless pair should move is a pick to make when fixing.

**Status (2026-12-01, `claude/acacia-newland-e77ca3`): half fixed: world making lays eagles (and nests) only at big trees still standing (`GiantTreePiece.standingBig`: past the young look, not lying, not a baobab's heap), with BUGS 540's fix that gives new land its young trees again. Left: an eagle whose tree falls later still keeps its home there (the second half, moving home).**

**Status (2026-12-21): fixed, the second half**: no perch left in 12 blocks and no nest, it looks within 32 blocks
(every 5 minutes) and that tree is its home from then on. Test `anEagleWhoseTreeIsGoneMovesToAnother`.

### R13-14 (B, proven, checked): a young eagle leaving home vanishes in front of a spectator

**In play (2026-12-01):** B. Watching a nest in spectator, the young eagle pops out of sight while still standing on
the nest, within 2 s of its leaving time.

**What is wrong.** A leaving eagle is discarded when `getNearestPlayer(this, 128)` is null
(`animal/MartialEagleEntity.java:336`), and that call leaves spectators out (`EntitySelector.NO_SPECTATORS`, vanilla
`EntityGetter` sources lines 102-109); `leaveHome` runs while it is still perched on its nest. Smaller: 128 is under
its 160-block drawing range, so a survival player 128 to 160 away also sees it pop; with a simulation distance of 7 or
less, a leaving eagle may stop ticking before it is 128 away and stay saved half gone (likely).

**Fix proposed.** Count every player, spectators too, out to the tracking distance; or discard it only once out of
every player's view.

**Status (2026-12-21): fixed**: gone only with no player, spectators too, within 160 blocks; one saved on its way does
not come back with the land.

### R13-15 (B, likely): the sticks the eagles can reach run out

**In play (2026-12-01):** B. Away from termite mounds a rebuilt nest, or new land's half-built one, can stall for good
short of finished.

**What is wrong.** `searchForLoad` takes only a stick that is the top block of its column, open sky over it
(`EagleMind.java:649-650`), but `GroundSticks` lays and drops sticks from the trunk out to 1.25 times the crown's
reach (`tree/GroundSticks.java:72`, `:92`), so about three quarters land under leaves; the cap of 6 a tree counts them
all (`:29`, `tree/Forest.java:815-817`), so a tree fills up under its crown and stops dropping unless termites eat them.
Rough numbers: a handful of reachable sticks an acacia, 6 to 20 from the 2 to 4 acacias in reach; a nest from nothing
takes 25, a half-built one at build 4 needs 21. `GroundSticks`' note ("built again from nothing in two or three days")
counts all sticks, not the reachable ones.

**Likely, because** it needs a soak to measure.

**Fix proposed.** Lay and drop sticks only where the sky is open (another spot when covered), or make the cap count
only open-sky sticks.

**Status (2026-12-02, re-check): open, to measure.** The eagle's look is unchanged (`EagleMind.java:666-667`: a stick
must be its column's top by `WORLD_SURFACE`, so a hanging wisp or thorn over it hides it too), and so is where sticks lie
(`GroundSticks.lay`, `drop`: out to 1.25 of the crown's reach). Two things changed with the new acacias: their crowns
cover less of the ground within their reach (an umbrella thorn about half, 496 columns of about 930; a camel thorn
about three quarters, 468 of about 630; `docs/plans/acacia-remake.md`, step 8's balance), so more sticks may lie under
open sky than the review's quarter; and only the new acacias drop sticks (`GroundSticks.drops`), so in a world made
before step 8 (its old acacias frozen) no tree drops any more. The soak still decides.

**Status (2026-12-21): fixed**: sticks are laid and dropped under open sky wherever a spot is found (`GroundSticks`, 24
tries), as many as before, so the termites' food is unchanged. Test `anAcaciaDropsItsSticksWhereAnEagleCanTakeThem`. How
fast a nest is built from nothing in a real savanna is not measured.

---

## Grade C

### R13-16 (C, proven path): a hunt pushed aside by a stick trip leaves an old target that is stooped on later with no checks

**In play (2026-12-01):** C. Rarely, an eagle that has already eaten today stoops on a far hare, or one near a player.

**What is wrong.** In `perched()` the hunt check (`:299-306`) comes before the build check, so it takes off with
`huntAfter = true`; in `climbing()` the load and fetch block (`:947-955`) runs before the `huntAfter` block (`:967-973`),
so it fetches instead, and `huntAfter` and `quarry` stay set. A later `climb()` with nothing to fetch runs `stoop()`
(`:1219`) on that old hare without `canHunt`, reach, the from-behind rule or a player check.

**Fix proposed.** Clear `huntAfter` and `quarry` in `fetch()` (or move the `huntAfter` block above the build block).

**Status (2026-12-21): fixed**: an eagle that took off after a hare goes after it first; `fetch()` drops any old target.

### R13-17 (C, proven path): landing on its perch can "gather" a stick lying far away

**In play (2026-12-01):** C. Rarely at 18:30, an eagle lands on its perch, plays `stick_gather`, and a stick up to 64
blocks away vanishes into its beak.

**What is wrong.** `landing()` gathers whenever `loadAt` is set and the beak is empty (`:1512-1514`), without asking
whether it landed by the load. A claim made on the perch (`:324-329`) and then 18:30 in `climbing()`'s first ticks:
`roosting()` sends it home (`:974`) before the fetch can run; `take()` then lifts the far stick (`:754`).

**Fix proposed.** Gather only in `FETCHING`, or `endTrip()` in `goHome()`.

**Status (2026-12-21): fixed**: it gathers only when the landing was down to a load.

### R13-18 (C, proven): its own mate counts as a rival in sight for calls

**In play (2026-12-01):** C. In a pair most calls are for its mate coming back into sight; a real rival does not make
it call while the mate is near.

**What is wrong.** `noticeCalls` (`:842-843`) counts every other living eagle within 48 blocks, mate and young too.

**Fix proposed.** Skip `e.mate` and its own nest's young.

**Status (2026-12-21): fixed**: its mate and its nest's young are no rivals.

### R13-19 (C, proven): a spectator near the hare spoils the catch

**In play (2026-12-01):** C. Watching a catch up close in spectator, the eagle never goes for that hare, or a stoop on
its way turns into a miss.

**What is wrong.** `Duets.fits` (`framework/.../entity/body/Duets.java:451-452`) uses `getEntitiesOfClass` with its own
filter, which keeps spectators (only the two-argument call adds `NO_SPECTATORS`, vanilla `EntityGetter` lines 59-60).
`findQuarry` then skips the hare, or a stoop under way misses (`EagleMind.java:1270`).

**Fix proposed.** Skip spectators in `Duets.fits` (shared: the lions' and otters' duets get the same fix).

**Status (2026-12-21): was already fixed (`ce42e2c33`)**: `Duets.misfit` leaves spectators out.

### R13-20 (C, proven): saved mid-meal, the taken hare plays its death again and vanishes

**In play (2026-12-01):** C. Save and reload while an eagle feeds: the dead hare under it plays its death clip again and
puffs away in about 2 s.

**What is wrong.** The hare's `DATA_TAKEN`, `takenBy` and `eaten` are not saved (`animal/ScrubHareEntity.java:99`,
`:113-114`, `:522-545`); the eagle comes back on the ground (its phase and `quarry` are not saved), and the hare takes
the plain death path (`tickDeath` `:452-455`).

**Fix proposed.** Save `Taken` on the hare.

**In play (2026-12-02):** C. Save and reload while an eagle feeds, carries a hare home or has one lying on its nest: the
hare puffs away (the dead hare under a feeding eagle plays its death again first); the chick's meal is lost.

**Status (2026-12-02, re-check): open, and wider since step 6:** the hare he carries home and the hare lying on the nest
are not saved as such either (`DATA_CARRIED`, `nestFood`, `ScrubHareEntity.java:107`, `:125`); after a reload each is a
plain dead hare long past its death clip and puffs away at once (`tickDeath`, `:561-564`), and he finds no hare by its
id and flies on empty (`MartialEagleEntity.holdPrey`, `:396-408`). **Fix proposed now:** save `Taken`, `Carried` and
`NestFood` (with its time) on the hare.

**Status (2026-12-21): fixed**: the hare saves that it is taken, carried or food on the nest, with its times. Tests
`EaglePreyTests` (three).

### R13-21 (C, proven): shells sink into an old nest after his top-up to step 32

**In play (2026-12-01):** C. After the male tops up an old nest, the egg shells in it are drawn sunk under the cup's
floor till the next egg.

**What is wrong.** `leaveShells` fixes the shells' `LOW` look from the nest at that moment (`block/EagleEggBlock.java:158-159`);
the top-up runs with the shells still there (shells count as an empty nest, `EagleMind.java:552-553`), and 31 to 32
raises the cup, but the shells keep `LOW=true`.

**Fix proposed.** When `addLoad` sets build 32, set `LOW` false on shells over the nest.

**Status (2026-12-21): fixed on the block's side**: the egg block follows the cup's height
(`EagleEggBlock.updateShape`).

### R13-22 (C, proven): a trip's claim is not saved, so after a reload her lining tuft can be built in as step 32

**What is wrong.** The load is saved (`MartialEagleEntity.java:481-483`), the claim is not, so after a reload `claim`
is 0 and `addLoad` (`EagleMind.java:798-811`) takes her lining tuft as a build step: on a build-31 nest it builds 32
and `relined` stays false (another trip); on builds 28 to 30 the tuft is lost.

**Fix proposed.** Save the claim (one number).

**Status (2026-12-21): fixed**: the claim is saved with the load.

### R13-23 (C, proven): the two birds can claim the same step for up to a second

**What is wrong.** `wantedStep` is kept for 20 ticks (`EagleMind.java:506-509`), so a bird whose answer was worked out
before its mate claimed claims the same step (`:533`, `:653`); where the next step takes the other kind of load (24 to
25, 26 to 27, 31 to 32) the later load is lost.

**Fix proposed.** Read the mate's claim fresh at the moment of claiming.

**Status (2026-12-21): fixed**: the mate's claim is read again at the moment of claiming.

### R13-24 (C, likely): a few block reads can load land on the game's own thread

**What is wrong.** `standOn(nest)` reads the nest's block with no loaded check (`EagleMind.java:1859`), reached from
`start()` (`:204-205`) for a carrying eagle or a young one at home loaded far from its nest. In `FETCHING`, `standBy`
reads the load's cell every tick (`:685`) and `isLoad` every 10 ticks (`:1426-1427`, `:1446`); that land may have
unloaded since the search. Every other far read checks `hasChunkAt`.

**Fix proposed.** Guard both; in `FETCHING` an unloaded load counts as gone (`endTrip`).

**Status (2026-12-21): fixed**: both guarded (`LandReady`).

### R13-25 (C, likely, to measure): where the eagle's cost sits

**What is wrong (guesses from counts, not measured).** `searchForLoad` reads up to `LOOK_COLUMNS` 2,048 columns a tick
(`EagleMind.java:467`, `:605-659`), each a loaded check, a heightmap read and one or two block reads: perhaps 0.3 to
0.8 ms a tick an eagle, for about 7 ticks of every 60 s with no load within 64 blocks, both birds of a pair scanning
(a baobab's nest worst: baobabs drop no sticks). A summoned eagle's first `home()` runs `findPerch` at reach 32 (about
3,300 columns, each walking down up to 48 blocks): a one-off spike of several ms in a forest. In world making,
`EagleNests.site()` rebuilds a map of the whole tree and runs up to 27 lane searches in every chunk the eagle tree
crosses (`worldgen/EagleNests.java:226-238`), not kept the way `FITTED` and `LITTER` are.

**How to measure.** `/antcolonies perf` in a big savanna by a half-built baobab nest; `Perf.NewLand.PLACING` for world
making.

**Fix proposed.** Spread the scan (for example 256 columns a tick); keep `site` by tree key.

**Status (2026-12-02, re-check): open, to measure.** The stick scan is unchanged (`LOOK_COLUMNS` 2,048 a tick). New and
small: while she stands on her nest with a chick she runs two entity searches every tick (`feedChick`: `nestFood`,
`chickNow`, `EagleMind.java:1795-1796`). World making: `EagleNests.site` is still worked out again in every chunk the
tree crosses, but a new acacia has about half the blocks of an old one (1,500 to 1,900 against about 3,300), so it costs
about half.

**Status (2026-12-21): open, to measure**.

### R13-26 (C, proven): eagles are denser than their notes say

**What is wrong.** Big trees are one per 4 by 4 chunks (`big_savanna_trees.json` spacing 4, since the dead-wood change
of 2026-10-25), not every 96 blocks as `EagleHomes`' note and the eagle plan say. So an eagle tree about every 128
blocks, and 72 percent of big trees are living, so most hold a pair: about 10 to 15 eagles loaded in a 12-chunk
simulation area of big savanna (a guess), plus chicks and young.

**What fits:** the 64-block range against trees every 64 blocks (neighbours meet, which suits the rival calls); the
stick reach covering 2 to 4 acacias. **What to watch:** hares (spawn cap 8) against 10 to 15 hunters a day, held only by
the dawn and dusk windows. A balance soak would tell.

**Fix proposed.** Put the notes right; watch the hares in the balance soak before changing a number.

**Status (2026-12-02, re-check): open.** The notes still say every 96 blocks (`worldgen/EagleHomes.java`'s class note).
Since step 8 and the quiet savannas there are a little fewer eagles than counted here: only at big trees still standing
(the 72 percent living and the standing dead), none in a savanna too small to live in. The new crowns reach 14 to 17
blocks (18 to 22 before), so the stick reach still covers 2 to 4 acacias. BUGS 538 (eagles hardly ever hunt) means the
hares are in no danger for now.

**Status (2026-12-21): the notes are right now (`EagleHomes`)**. The hares under the better hunt (BUGS 538's fix) are
not soaked: see the report in `docs/plans/martial-eagle-game.md`.

### R13-27 (C, proven): when one of a pair dies, the other never takes a new mate

**What is wrong.** `pairWith` is called only in world making (`EagleHomes.java:54`). A lone female never relines or lays
(`EagleMind.java:543`, `:1629`); a lone male's nest stops at step 26 for good, the down being hers alone (`:529-531`).
Acceptable for now (eagles are only laid with the land); it matters once eagles can be lost often or a new eagle can
come.

**Fix proposed.** None now; a step of its own if the eagle's life grows (a lone adult finding a lone adult).

**Status (2026-12-21): open on purpose**: a step of its own.

### R13-28 (C, proven): a nest drops 4 to 8 sticks at any build

**In play (2026-12-01):** C. Breaking a one-stick nest gives up to 8 sticks.

**Where.** The nest's loot table `eagle_eyrie.json` gives 4 to 8 whatever the build.

**Fix proposed.** Drops by build (about one stick in four builds, at least one).

**Status (2026-12-21): fixed**: one stick in four builds, at least one (loot table).

### R13-29 (C, likely): eagles hang still in the sky at the edge of the ticking land

**In play (2026-12-01):** C. With a simulation distance under about 10 chunks, far eagles are drawn but frozen mid-air,
gliding in place.

**What is wrong.** It is drawn and tracked to 160 blocks (`DRAW_DISTANCE`, `clientTrackingRange(10)`) and new land's
eagles are laid 40 blocks over the foot (`EagleHomes.ABOVE`); outside the ticking chunks they do not move. Vanilla
behaviour made easy to see by the long drawing range and the height.

**Fix proposed.** A drawing-range pick, with round 4's draw distances (R4-18).

**Status (2026-12-21): open**: a drawing-range pick.

### R13-30 (C, likely): she gets off the nest for his hare only when he comes within 32 blocks, and his wait can keep him farther

Found 2026-12-02 in step 6's code (the re-check above).

**In play (2026-12-02):** C. Now and then the male circles out past his nest tree for a minute with a hare, then lets
it fall from the air while the female sits on in the nest; the chick goes without.

**What is wrong.** He waits while she stands on the nest (`laneBusy`, `EagleMind.java:1735`), circling between his
staging point and a point 12 blocks past it (`homeToNest`, `:1967-1974`); she gets off only once he is within
`ROOM_SIGHT` 32 blocks of the nest (`makeRoom`, `:1763`). The staging point lies past the line-up point (the lane's
mouth and 5 blocks out) by 6, 10, 14, 20 or 28 blocks, the first with a clear run down, 3 over the tree's top. Rough
numbers for a grown umbrella thorn (a mouth about 8 to 13 blocks out, the tree's top about 10 over the nest): a staging
point 6 or 10 out comes within 32 every lap; one 14 or more out never does, and after `2 * WAIT_MOST` (60 s) he lets the
hare fall (`:1944-1956`). Coming in from the tree's far side he may pass near enough on the way; from the lane's side
he may not.

**Likely, because** the mouths and staging distances are guesses from the trees' sizes; the step 6 test starts him 30
blocks off (`EagleNestTests.heBringsAHareHomeAndSheFeedsTheChick`).

**Fix proposed.** One rule fewer: no distance. She gets off for him once he is coming home with a hare and waiting on
her (his wait begun), or anywhere in his range (an eagle's eyes would see him much farther than 32 blocks).

**Status (2026-12-21): fixed**: she makes room for him within 32 blocks, or as soon as he is waiting on her.

### R13-31 (C, proven path): two of step 6's marks outlive a flush or a hit

Found 2026-12-02 in step 6's code (the re-check above).

**In play (2026-12-02):** C. Flushed off the nest just after dropping a hare, he later flies back to the nest once for
nothing; flushed during her call for his hare, she later takes off from the nest after an ordinary call (at dawn, at a
rival), circles and lands again.

**What is wrong.** `delivered` is cleared only when his stay on the nest ends (`perched()`, `EagleMind.java:296-302`); a
flush (`:291-294`) or a hit (`hurt`, `:1464`) takes him off with it still set, and `sitOn()` (`:1655`) sends him back to
the nest. `roomCall` is cleared only when her call ends (`makeRoom`, `:1751-1758`); flushed mid-call it stays set, and her
next `PERCH_CALL` on the nest is taken for it.

**Fix proposed.** Clear both in `takeOff()`, the one way off a perch.

**Status (2026-12-21): fixed as proposed (`takeOff`)**.

### R13-32 (C, proven): the chick's hare is taken away by Minecraft's far-off rule

Found 2026-12-02 in step 6's code (the re-check above).

**In play (2026-12-02):** C. Watched from more than about 128 blocks off, the male flies home with empty talons, or the
hare on the nest is gone before she feeds it.

**What is wrong.** A dead hare is checked for removal like a live one: `removeWhenFarAway` is true past `KEEP_NEAR` 96
blocks from every player (`ScrubHareEntity.java:569-571`), and vanilla `Mob.checkDespawn` (run for dead mobs too)
removes it at once past its spawn group's 128 blocks. A hare carried home or lying on the nest is no exception, and
the male then lets go of nothing (`MartialEagleEntity.holdPrey`, `:407`). Eagles tick out to the simulation distance,
often farther than 128. The kill an eagle eats on the spot goes the same way, but that eagle is already fed.

**Fix proposed.** A taken hare (under its eagle, carried, or on the nest) is never removed for being far:
`removeWhenFarAway` false while `taken()`; its own timers already remove it.

**Status (2026-12-21): fixed as proposed** (`ScrubHareEntity.removeWhenFarAway`).

---

## Found sound (no finding)

- **Duets:** begin, end and cut in order between the two partners; a partner dying, unloading or despawning; no hare
  taken twice (`grazing()` leaves out hares in a duet or taken).
- **The stoop's plan:** units, guards against a zero-length way, the last step landing on a whole tick.
- **No phase without a way out** in the flight and hunt.
- **Keeping for good:** `requiresCustomPersistence`, never despawns, its own group, no spawner and no biome modifier, as
  designed. Links between eagles are saved as UUIDs and found again with `getEntity`. Positions, load, relining and
  top-up flags, the life's wait and the egg clock (game time) are saved; the mind restarts cleanly through `start()`.
- **Nothing grows without end:** one egg, chick or young a nest at most; the nest stops at build 32; 6 ground sticks a
  tree at most. Adults never die of age; a killed eagle never comes back, as designed ("kept for good, only in new land").
- **World making** writes blocks only inside its chunk box (an eagle may be laid in the next chunk, 4 blocks over the
  edge, which the region allows).
- **Spectators** do not flush it; Peaceful does not remove it. Entity searches run every 10 to 20 ticks; plans every 10.

## Gaps in the tests (from the game's side)

No test covers: world making laying a pair, nest, egg or chick through a real region (it would have caught R13-1); save
and reload of a pair, a carrying eagle, a young eagle at home or a chick; the nest tree dying, falling or cut and what
becomes of nest, egg and eagles; the young eagle's leaving with spectators or far players; a clock set back
(`/time set`); the nest's land unloaded while its eagle ticks; an eagle with no tree (spawn egg, `/summon`, a fallen
tree); a cost bound on the eagle's tick or the stick scan.

## Found outside the eagle

- **BUGS 540 (first numbered 539, taken twice):** new land's young savanna trees can never be placed (the exclusion zone against the big trees always
  covers every place they could go, since the big trees' spacing became 4 on 2026-10-25). Matters to the eagle only if
  fixed without R13-13's "standing big trees only": `GiantTreePiece` would give a quarter of all young trees an eagle.
