# The honey badger climbs real trees in the game (planned 2026-12-12; step A built 2026-12-12)

The user, 2026-12-12: "Yes plan out his climb up real trees". Step 3 of `docs/plans/honey-badger-game.md`: the climb the user
approved on the pages "The Badger Climbs Real Trees" and "The Badger's Back Comes Alive" (made offline:
`docs/plans/honey-badger-hive-raid.md` step 2, `docs/plans/soft-spine.md` steps 1 to 4) played by the real badger on the trees a
player walks up to. The raid at the comb (step 4 there) goes at the top of it. Numbers are my picks unless measured.

## What a player sees

1. He trots to the foot of the tree, to the face his way goes up, turns to it, and puts his nose to the bark.
2. He rears, hops on, and hitches up the bark: claws hooked, back rounding before each push, tail trailing. Where the way
   goes out on a limb he hauls himself over the edge and walks up its top; else he climbs the bark to beside the comb.
3. At the comb he stops and sniffs at it (till step 4 gives him the raid there).
4. He comes back the same way: backward down the limb, over the edge, tail first down the trunk, a hop off, `shake_off`.
5. **He holds on.** Hit on the trunk he bares his teeth and climbs on (nothing scares him); on the ground again he deals with who hit him, if
   they are still there. Killed up there, he lets go and falls.
6. **The tree changed under him** (chopped, burnt, grown into his way, the tree falling): he lets go, drops, lands on his feet
   unhurt and shakes himself. (Honey badgers do tumble out of trees.)

**Till the raid is in, he climbs only by command** (`/antcolonies badger climb`): a badger going up to a comb to do nothing
there has no reason to go (the user's rule: every clip for a real reason). With the raid he goes by himself, hungry.

**His pace: one and a half times the page's** (my pick; one number). At the page's pace the way up takes 55 seconds on the middle
tree and 94 on the longest, and the same again down: up to three minutes. Faster, 37 and 63. His paws then step about twice a
second, a busy badger's pace. If it looks hurried in the game the number goes back.

## How it is built

**The starting idea: the climb is one clip made for that one tree, once, before he goes up.** Nothing is worked out while he
climbs, so nothing can jolt or lag. `tools/badger_lay.py` already does exactly this (it finds his way, lays the ready-made moves
along it, finds each paw's grip on the real wood, and fits his body to them); the game gets the same rule in Java:

1. **The wood read** (`climb/Wood`): the tree's blocks in a box round his way, at quarter size (trunks whole blocks, limbs their
   stored cubes, `LimbCubes`), read on the game's own thread, then handed to a background thread. The reading is the survey's
   (`BadgerHiveReachTest.Scene.fill`), moved out of the test so there is one copy.
2. **His way** (`climb/ClimbWay`: the offline `Way` and `Rail`): from open flat ground at the trunk's foot to beside the comb.
   No way, or ground that is not flat for his body's length before the face: he does not go.
3. **The climb laid** (`climb/ClimbLayer`: the offline `Layer`): every game tick's place of his body and turn of each bone.
   The way up first, the way down while he climbs.
4. **Judged before he goes:** the offline checks run on it too; a tree where something of him is over a pixel out of place on more
   than one tick in twenty he leaves alone. One rule instead of special ones for odd trees. (Corrected in step A: the plan's line
   was one tick in five with any fault, which turned down climbs that look right; "Step A, as built".)
5. **Played:** the server moves his box along his body's place, no falling, no pushing, no pathfinding (`noPhysics`, as the spider
   in its shaft, `SpiderDen`); the game draws him exactly where the laid climb has him, his bones straight from it. No leg
   sums while drawing: **measured**, between two ticks a holding paw drifts at most 0.10 px (the line for a sliding foot is 0.15).
   In multiplayer the laid climb is sent once to who sees him (**measured** about 42 KB packed on the standard tree, less than a chunk or two).
6. **The wood watched:** the blocks within his next second of climbing are compared with what was read; one differs, he lets go.

The moves themselves come from a data file written by `tools/badger_climb_game.py moves` (`climbs/honey_badger.json`), so a move changed
offline changes in the game with no code. `badger_lay.py` stays the rule's home: changed there first, then copied, as the
python's rail and the soft joints.

**Why not simpler?** Laying the moves with no fit to the tree is what the user saw first and found stiff and jolting. Making the clips
ahead of time for every tree cannot be: no two trees are alike, and they grow. Letting each player's own computer lay it would
hide the work from a server, but two copies could then disagree about where he is.

## Measured for this plan (2026-12-12)

**Which trees he can climb with the moves he has** (120 of new land's acacias with a comb, every fourth of the survey's 481; his way
found by the offline tool, 4 minutes at most a tree; flat ground round the foot):

| | trees | |
|---|---|---|
| he can climb | 76 (63%) | 44 up the bark to beside the comb, 32 over an edge and out on a limb |
| a shelf in the way | 20 (17%) | the trunk leans and steps back 2 to 6 blocks up: a ledge half a block to a block and a half deep, then bark again |
| not answered in 4 minutes | 16 (13%) | the offline search is slow; the Java one will tell |
| no flat ground at the face | 1 | |
| no way at all | 7 (6%) | leaves in every way (the survey's own answer) |

- 71 of the 76 end with the comb in his reach (my estimate of it, as the survey's): all 71 clinging beside it, 43 of them from the limb too. The
  other 5 end 0.3 to 0.8 blocks short: he climbs there by command, but the raid must leave them alone or lean further.
- **Grown figs: none yet.** All four tried have a root ledge two blocks high at the foot, the same shelf.
- **The time to lay a climb:** the offline tool takes about 0.7 seconds a tick of climb (6 minutes for the shortest page tree, 35 for the longest,
  eight at once), over half of it the last look for grips. Java should do such sums about a hundred times faster (a guess): 2 seconds for the way up the
  shortest, 10 for the longest, on a background thread while he walks to the tree. **This is the plan's biggest unknown, so step A
  measures it first.**

**For the raid's plan (step 4), found on the way: 6 in 10 wild hives are in tree holes** (`tree_hole_balance.txt`: 228 in holes, 158
hanging), and the raid is planned for hanging combs only. With his 96 blocks of roaming, a climbable hanging comb would be in reach of about
one badger in six; the holes add one and a half times as many hives again. Real honey badgers are known for digging
bees out of hollow trees, so I recommend a third raid, his arm in the hole, after A and B. The way up to a hole: of acacias alive,
one in four has a straight face from the ground to its hole, the others a shelf or a lean on the way, so it too wants step D. And he should
smell a hive from further than he roams (about 160 blocks; the hive book knows them all): step 4's number.

## The steps

- **A. The rule in Java, matched to the page: built 2026-12-12 (below).** `Wood`, `ClimbWay`, `ClimbLayer`, the moves' data file. `badger_climb_game.py golden` writes its
  answers for three page trees (7: short and straight up; 2: round a corner; 8: over the edge and out on the limb); a build test holds the game to them,
  stage by stage (the way, the line, the grips, his body, every bone): done when no part of him is more than 0.05 px off. Where two grips score
  the same to the last digit the test takes either. The laid climbs drawn from the game's own numbers on the page's viewer,
  beside the approved ones. **The time measured**: done when the way up is ready in 5 seconds on 9 trees in 10 (his walk to the tree and a sniff at its foot). If it is not: the last look for grips
  made quicker by throwing out hopeless spots early (same answers), then his holds shared out over several threads. The 16 unanswered trees answered.
  Nothing to see in the game yet.
- **B. He climbs in the game.** `/antcolonies badger climb` sends the nearest badger up the nearest tree with a hanging comb (or the one looked at)
  and says why not when he cannot. The walk to the foot, his first ticks eased from where he really stands, up, the sniff, down, the shake;
  his box beside the wood, his look and his day's goals off meanwhile. Game tests (`land`): up and down a bark tree and a limb tree, his box
  never in a block, his place where the laid climb says on every tick, he ends on the ground at the foot and goes back to his day. The
  user watches him.
- **C. What can go wrong.** Hit, killed, the tree chopped, felled, burnt and grown under him; a player or an animal standing at the foot; the land
  unloading while he is up (saved up there he is put back at the foot); two badgers wanting one tree. A test each. Then **a count in real new
  land** (a soak, `tools/hole_soak.sh`'s way): of the trees with a hanging comb, how many he can climb with real slopes, roots, tufts and sticks at
  their feet. The survey's ground is flat, so the 63% will be lower; if it is under half (my line), step D comes before the raid.
- **D. The shelf** (offline first, on a page for the user's OK, then into the game as one more move): up onto a ledge a block deep and on up the
  bark behind it, and back down. It opens 17% more acacias, the figs, and most holes. It needs only the offline tools, so it can be made while B and C
  go on.
- **Then step 4, the raid**, with its clips (being made offline in their own session), the bees' answer, and his going by himself.

Films of B and D are written as scenes and wait for the user's go.

## What could go wrong with this plan

- **The sums are too slow in Java** (A's done line): the rule can be cut without changing its look only so far; past that, fewer rounds means a
  different fit, to be looked at again.
- **Tiny differences grow:** the fit goes round three times, so a grip chosen differently by a hair changes what follows. The test compares stage by stage, each
  fed the offline answer of the one before, so a real mistake is told from a coin toss.
- **The ground at real trees' feet.** Known only after C's count.
- **Faults still left in the approved climbs** (one tick in 20 to one in 7, mostly a tenth to half a pixel): unseen at play distance I think; the film will tell.

## Step A, as built (2026-12-12, the user: "Yes start step A")

**The game works out the approved climbs itself, to a ten-thousandth of a pixel.** Package `com.antcolonies.savanna.climb`, with no badger in
it but in the data file, so another climber can use it:

| | |
|---|---|
| `TreeClimb.plan(moves, wood, start, goal)` | the whole climb, up and down; `why` says why not (null: he climbs) |
| `WoodReader` | the world's blocks at quarter size: wood, leaves in the way, ground, a comb's wax (`read(level, foot, from, to)` for step B; the tree survey reads through it too, one copy) |
| `Wood` | that copy, asked by everything else; on no game thread |
| `ClimbWay`, `Rail` | his way and the smooth line along it |
| `PlainClimb` | the ready-made moves laid end to end |
| `ClimbLayer`, `Paw`, `Curve` | the grips, his body fitted to them, the last grips |
| `Posture`, `LegReach`, `ClimbCheck` | his bones posed, the legs solved, the checks |
| `Moves` | `assets/antcolonies/climbs/honey_badger.json` (506 KB) |

- **The match** (`ClimbRuleTest`, in every build, 30 s): page trees 7, 2 and 8, each stage fed the offline answer of the one before: 4,768 ticks, no
  part of him more than 0.0001 px off, the faults the same ones. Where two grips are as good as each other to the last digit (one each side of
  his stride's spot) the two sides may pick differently; the test counts that as right. `python tools/badger_climb_game.py look` lets the
  game climb the page's eight trees with nothing fed to it, beside the page's: the same climbs but for such a pick near the foot of four of them
  (about 70 ticks each, 1 to 3 px, looked at: as good).
- **The time** (481 trees, the whole climb up and down, one thread): half within 2.6 s, **9 in 10 within 4.9 s**, the longest 8.6. The
  done line (the way up in 5 s on 9 in 10) is met with the way down thrown in. A hundred times faster than offline.
- **The trees** (all 481 of the survey's with a hanging comb):

| | trees |
|---|---|
| **he climbs** | **290 (60%)** |
| it would look wrong | 64 (13%) |
| the top over the edge under two blocks long (the shelf, step D) | 58 (12%) |
| no way up (why is not looked at yet; step D may open some) | 44 (9%) |
| leaves in every way | 23 (5%) |
| no flat ground at the foot | 2 |

- **What "would look wrong" means was changed.** The plan's line (one tick in five with any fault) turned down 50 more trees whose climbs look
  right: the checks are far finer than an eye, and most of their faults are a belly a third to half a pixel into the bark. Now each tick has
  one number, how far the worst of him is out of place (`ClimbCheck.off`: himself in the wood, a paw off its hold or in the wood, a
  slide), and he leaves a tree alone when it is over a pixel on more than one tick in twenty. All the page's trees pass (tree 6, the worst,
  2 in 100). Looked at: the worst moments of three trees just inside the line.
- **Corrected from the plan.** The 16 trees "not answered in 4 minutes" have no way up with today's moves: the search went on over the open ground
  for ever. It now stays within 3 blocks of the tree (offline too, `badger_climb.FENCE`). And an acacia's root step is the tree's wood by its
  own low shape, not a full block: he does not start his climb standing on one, nor step from the ground onto a low top but by the haul.
- The tree survey (`BadgerHiveReachTest`) gives the same answers as before for every acacia; the figs' numbers moved a little (their root steps
  read by their real shape).

**For step B, found on the way:**
- `ClimbWay` needs to be told where to go: today the survey's own search (`BadgerHiveReachTest.search`) gives the foot and the spot beside the
  comb. In the game `ClimbWay` should pick the spot itself: the cheapest one from which the comb is in his reach.
- The command should be able to send him up a tree he would leave alone, so the user can judge the line himself.
