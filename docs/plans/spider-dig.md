# The king baboon spider digs its own burrow (planned 2026-12-05)

The user, 2026-12-05: "lets make an animation for a tarantula on digging its own burrow but first lets plan it out
analyze all the effects and blocks that go into the burrow and lets make a plan before starting and also we will use
artifacts to show the animations for this session". This is the hunt plan's part G, "digging the burrow"
(`docs/plans/spider-hunt.md`), left out of `docs/plans/spiders-in-the-world.md` ("Later, the user's call") as a step of
its own. Animals are fun first: every number here is my pick, inspired by the real thing. The plan page is the artifact
"How the Spider Digs" (`references/spider_dig_plan.html`).

## The idea in one line

A spider with no burrow picks a flat spot at dusk and digs the burrow the game already knows (mouth, shaft, chamber, silk,
guard), **a quarter block at a time**: each trip it bites the soil loose at the face, gathers it into a ball, backs up and
out with it, turns round and flicks it away. Every trip shows in the world (the hole a quarter block deeper, a ball of
soil landing), and the **blocks themselves are the dig's memory**, so nothing is lost when a chunk unloads.

## The real thing (what is taken)

What is known, and how sure:
- **What digs:** tarantulas in a lab dug with their chelicerae (the jaws' big base segments, fangs folded) and their
  first two pairs of legs (Hembree's lab study of three burrowing tarantulas, read from its summary; the full paper was
  too big to fetch). The jaws loosen; legs I and II rake the loose soil back under the body.
- **The spoil:** burrowing spiders either carry the loosened soil up and drop it on the surface or fling it out of the
  opening (the same study). Trapdoor spiders roll it into a ball and throw it out; a wolf spider flings its compact
  pellets away from the entrance with a quick kick of legs I; another wolf spider binds its pellets with silk. Not known
  for king baboons in particular.
- **The silk:** the burrows' openings were lined with thin layers of silk (the lab study); the game's burrow already has
  its lining and the threads round it.
- **The burrow:** king baboons dig deep near-vertical burrows among the roots of acacia bushes, said to reach 50 cm (a
  keeper's site, not a measurement), often under plant cover.
- **Not known (my picks below):** whether a king baboon turns round in its burrow or backs out with its load (our shaft
  is too narrow to turn in, so it backs out); how long a real one takes (keepers' tanks suggest a night or two for a
  tube; not checked); how many trips.

## What a player sees

1. **Dusk, no home.** A spider with no burrow (a spawn egg's, or one whose burrow was broken) comes out of cover at
   18:00 and walks to a flat spot near its home (the same spot rule as new land's burrows: the mouth's block and its 8
   neighbours at one height, the ground round the shaft and chamber solid). It feels round it (`sense`, the clip it
   has), then plucks out the grass tuft on the spot (`dig_pluck`; the tuft breaks with its own bits and sound).
2. **The trips, 13 of them**, each the same cycle (about 12 s near the top, 30 s at the bottom):
   - **Down** head first to the face (`dig_down_N`).
   - **Bite** (`dig_bite_*`): the jaws work into the soil one side then the other, bits of earth flying; legs I and II
     rake it back to the palps; the palps and jaws close round a ball of soil (the `take` mark): **the floor drops a
     quarter block** under it, the dug soil now in its jaws.
   - **Up** rear first with the ball (`dig_up_N`, the way down played backwards, a little slower), out over the rim
     onto the ground west of the hole (the side away from the chamber).
   - **The flick** (`dig_toss`, three ways: left, straight, right): it turns half round, lifts its front and kicks the
     ball away with legs I and the palps; the ball flies a short arc, about a block, and lands with a puff of dust
     2 blocks from the hole's middle, just past where the silk will lie. It flicks toward whichever of the three blocks there has the fewest balls (its
     reason: it keeps its doorstep clear), so the spoil fans out.
   - It turns back to the hole and goes down for the next.
3. **The order of the 13 trips:** the mouth 4, 8, 12 px deep and through (4 trips), the shaft below it the same (4), the
   shaft's side opened into the chamber (1), the chamber dug in 4, 8, 12 px and then hollowed whole (4).
4. **The lining** (`line_mouth`): back down to the shaft's foot and slowly up rear first, its spinnerets sweeping side
   to side, the silk drawn out to the walls (as built the shaft is wider than their sweep: they never touch the walls);
   as they pass the mouth the silk lining appears on its walls and rim (the mouth block swapped for the real one).
5. **The threads** (`lay_threads`): out over the rim, one slow walk round the hole, its abdomen dipping to dab its
   spinnerets on the ground; a silk block appears on each of the 8 blocks as its spinnerets pass (a plant there gives
   way, as new land's burrows clear them).
   **The silk drawn out** (2026-12-05, the user: "add the silk strands for me to judge them in the artifact and make 3
   variants", after asking whether the abdomen could shoot a web): strands from the spinnerets to where their silk
   sticks, in one of three looks (the user picks): fine threads, silk bands or spun out (step 3's "As built").
6. **Home.** Down head first, round in its new chamber, up into the sit, and from then on the burrow life it has today.
   About 5 to 6 real minutes from start to the sit: begun at 18:00, done about 1:00, so a player watching sees it all
   in one sitting.
7. **By day, unfinished:** if dawn comes first (a spider set down late at night), it rests in its hole head down at the
   face once the mouth is dug through (out of sight a block down), or before that in cover as today, and goes on at the
   next dusk from where the blocks say it got to.
8. **The fresh spoil:** the balls of soil lie in a fan past the silk on one side and crumble away, about one ball every 2
   game days (gone in about 10): a fresh burrow can be told from an old one. New land's burrows have none.

A dig night is not a hunting night (it is busy; it never starves). A spawn-egg spider set down by day starts at the next
dusk; one set down at night starts at once.

## All the blocks that go into the burrow

The finished burrow (built in part A1, unchanged):
1. **`spider_burrow_mouth`**, the grass layer's block with the 8 px opening (corners stepped), the ring round it, the silk
   rim on top and the lining inside; keeps the guard; broken, it ends the burrow.
2. **`spider_burrow_shaft`**, the block under it: the same ring of earth, open from its middle out through one side into
   the chamber (its `facing`).
3. **The chamber**: the warthogs' shadow air (`burrow_air`), a block beside the shaft's foot.
4. **`spider_silk`** on the 8 blocks round the mouth (side or corner, turned to face the mouth), no collision, the tap.
5. **`spider_burrow_guard`**, two blocks over the opening: invisible, a wall to route planning only.

New for the dig:
6. **`spider_dig`, the earth being dug**: one block with three ways of being cut, as the ring's own rule
   (`SpiderBurrowRing.opening`) plus a floor:
   - `cut=top_grass`: the grass block cut down from its top in the opening's shape, its floor at `depth` 1 to 4 (4, 8,
     12, 16 px; 4 is through, the mouth before its lining); grass on top, the grass side overlay on the cut's top
     pixels, fresh dark earth below and on the floor.
   - `cut=top`: the same in plain earth (the shaft before its side is opened).
   - `cut=side`: cut in from its `facing` side, the shaft's slot 8 px wide and the block's height, `depth` 1 to 3 (the
     chamber before it is hollowed).
   Its shape from the same rule (a player stands over the half-block hole as on the mouth), its light let in as the
   mouth's (`BurrowAirBlock.LIGHT_BLOCK`, so the spider in it is never drawn black), the guard kept over it from the
   first trip, breaks to dirt. Models written by `tools/spider_burrow_blocks.py`, as the burrow's.
7. **`spider_spoil`, the balls of soil**: flat on the ground (no collision, as the silk), `balls` 1 to 5 drawn as little
   clumps of the dug earth, needs ground under it, a plant there is buried by it, crumbles a ball at a time on random
   ticks (about one every 2 game days), breaks to nothing.

Not a block:
8. **The ball of soil**: drawn in its jaws from the `take` mark to the flick (the holds file, as the bolus), then in
   flight along the path the toss clip carries (written by the clip maker as a clip's path is) to its `land` mark, where
   the spoil gains a ball.

The finished blocks appear only when their part is finished (the shaft block when its side is opened, the shadow air
when the chamber is hollowed, the mouth when lined), so `SpiderBurrow.whole` stays true only of a finished burrow.

## The effects

- **Bits of earth at each bite**: the dug block's own crack particles (grass on the first trips, dirt below), 2 to 4 a
  bite, at the jaws.
- **The floor dropping a quarter block** at the `take` mark (one block change a trip).
- **A puff of dust where a ball lands** and the spoil gaining a clump.
- **The tuft plucked**: the plant's own break bits and sound.
- **Sounds** (Minecraft's own, my picks): a soft rooted-dirt scrape pitched up at each bite, a small gravel tap where a
  ball lands; silk is silent.
- **The lining appearing** at the `lined` mark, **the threads appearing** one by one at the `thread` marks.
- **The spoil crumbling** over the next days.

## The clips (made by Claude with the tools)

`tools/spider_burrow_clips.py` grows a staged burrow: its `solid()` and the tracks' profiles take the stage (the floor's
depth, the side's cut), so every clip is planned and checked against the blocks as they stand on that trip. The clip map:
- start: idle → `sense` → `dig_pluck` → `dig_down_0`.
- a trip at stage N (0 to 12): `dig_down_N` → `dig_bite_*` → `dig_up_N` → `dig_toss_left|straight|right` → `dig_down_N+1`
  (`turn_round` inside the toss, as it is today outside).
- end: `dig_up_12` → `line_mouth` → `lay_threads` → `shaft_down` → `shaft_up` (round in the chamber) → `mouth_sit`.
- interrupted: today's display or dive where it stands (below).

About 37 clips: 13 downs, 13 ups (the downs played backwards when made, as `shaft_back_down` is `shaft_up`'s), about 5
bites (one for each pose that differs: the three shallow pits with the back legs outside, the deep floor head down, the
side face), 3 tosses, the pluck, the lining, the threads. Each goes through the animation steps (`spider-hunt.md`, "How
each clip is made"): a reference first, footholds before motion, checked at 0.75, 1 and 1.1 of its size against its own
stage's blocks (nothing in the earth, feet within 1 px of their holds, the legs' lanes, every seam), the page, then the
game filmed frozen from three sides and at real speed.

**References to read first (muted, frame by frame, in the browser pane):** a tarantula digging in a keeper's tank, a
trapdoor spider rolling and throwing out its ball, a wolf spider carrying a pellet out of its burrow and flicking it.

**Read (2026-12-05, muted, frame by frame in the browser pane):** two keepers' videos of king baboons at their tanks'
glass. The first ("Pelinobius muticus burrowing", `W8ysCcA0wDA`, handheld through the glass at a tunnel's end) was too
blurred to read beyond the spider head first at the tunnel's face. The second ("'Queen' Baboon Tarantula Excavating Dirt
for her Burrow", `wX44N0IqPYc`, 6.5 minutes, a big female at a fresh hole) shows the cycle:
- **Digging at the mouth, head down, rear up:** for over a minute at a time (205 to 271 s) only its abdomen shows,
  sticking up out of the hole and rocking as it works, its back legs braced on the rim and the ground outside; the bites
  themselves are out of sight.
- **The haul, rear first:** it comes up and out backwards, abdomen first, its back legs feeling for the rim behind it
  (19 to 21.5 s); out on top its legs I and palps are held up and forward with their tips curled down round the load in
  front of its jaws (21.5 to 24 s), and it backs off from the hole before it stands.
- **Back in head first:** it walks round, turns and goes down head first (72 to 78 s).
- **Not seen:** the bite's detail, and where the load went (out of frame by the glass); no flick in either video. The
  flick stays the wolf spiders' and trapdoor spiders' (the spoil bullet above). No whole trip was caught uncut, so the
  trip's time stays my pick (12 to 30 s, sped up for play).
- **Taken:** the shallow bite is the reference's rear-up pose; the haul is rear first with legs I curled round the ball
  (the plan already had it rear first); the turn round on top and back in head first match `dig_toss` then `dig_down`.

## The Minecraft side

- **The dig is the den's** (`animal/SpiderDen`, a mode beside its burrow life): the spider rides the burrow's fixed spots,
  each clip carrying its path in the burrow's frame (no collision, no falling, its box slimmed), as today.
- **The blocks are the memory:** the spider saves only its dig's site (mouth and chamber way); the stage is read from the
  blocks, so a spider unloaded mid-trip comes back at the rim and starts that trip again.
- **The end is a laid burrow:** the last trip leaves exactly `SpiderBurrow.lay`'s blocks and sets the spider's den site,
  so the burrow life and the mouth strike (BUGS 589, `SpiderDen`) work as for a burrow laid with new land (the note from
  the strike's session, 2026-12-05).
- **The site:** its home spot if it fits, else the nearest that does within 8 blocks of home (new land's flat-spot rule
  and `SpiderBurrow.unfit`), the chamber's way the first that fits from a random start. None near: it lives as today
  and looks again the next dusk (one search a night).
- **A dig spoiled:** a dug block broken, or a block put over the hole: its dug blocks go back to the ground they were
  (grass on top, dirt below) at once, no half-dug holes left, and it starts elsewhere the next dusk.
- **A threat while digging:** in the hole a block or more down, it waits at the face till nothing has come within 5
  blocks for 30 s (as the dive's wait); nearer the top, it drops its ball and gives the display or runs as today. Then it
  starts that trip again.
- **The command:** `/antcolonies spider dig [stage]` lays a dig at the player's feet at a stage (0 to 15), and
  `/antcolonies spider dig start` puts a spider there to dig on from it (part B), for the tests and films.
- **Size:** the spider's clip file is already 16 MB; 37 more clips could add several. Measured in step 3; if too big,
  still bones left out of the dig's clips first.

## Steps

1. **The look, on a page (offline).** The dig's block models (the pit at its four depths with grass on top, the shaft cut,
   the chamber's tunnel), the spoil's five looks and the ball, by `tools/spider_burrow_blocks.py`; the burrow page
   (`tools/spider_burrow_preview.py`) with a slider through every stage and the spoil fanning out. Shown as an artifact;
   the user's OK on the dug earth's colour and the spoil (a looks call).
   **As built (2026-12-05, `claude/spider-strike-prey`; waits for the user's OK):** `tools/spider_burrow_blocks.py`
   writes 16 new models: `spider_dig_top_grass_1..4`, `spider_dig_top_1..4` (the ring's own rule, `ring_model`, with a
   floor at 12, 8, 4 px and none at depth 4), `spider_dig_side_1..4` (the tunnel 8 px wide and the block's height, cut
   in from its west side to 4, 8, 12, 16 px; the block state turns it), `spider_spoil_1..5` (each ball a clod 2 px across
   and 1.5 high with a lump on it and two crumbs, on 5 fixed spots in the block); the old models and textures come out
   byte for byte the same. **Changed from the plan (my picks):** only the dug face is fresh earth (the pit's floor, the
   tunnel's end wall); the walls are the finished blocks' own (the grass block's side at the mouth, plain dirt below), so
   nothing changes colour when a part is finished. The fresh earth and the balls use the warthogs' dug earth
   (`antcolonies:block/spoil`), no new texture, each ball's patch of it chosen with no grey pebble in it (a pebble crumb
   looked like a stone). The ball held in the jaws is one ball of the spoil model (drawn in steps 2 and 3). The block
   states come with the blocks in step 4. The page is the dig's own, `tools/spider_dig_preview.py` writing
   `references/spider_dig_look.html` (the artifact "The Spider Digs: the Look"), the approved burrow page left as it is:
   16 stage buttons and Play, cut open, the spider for scale, five cameras; it draws every block from its model file
   with Minecraft's own grass and dirt (faces culled as Minecraft culls them; a face beside a model drawn only where the
   model leaves it open). The spoil on the page fills its 3 blocks in turn (5, 4, 4 at the end), each block turned its
   own quarter (random in the game). Underground the dug face is in the burrow's shadow, as the burrow page's light
   guesses.
2. **The references and the key poses.** The videos above read frame by frame; key poses of the shallow bite, the deep
   bite, the haul up with the ball and the flick, on one page to the user (the step's only ask).
   **As built (2026-12-05; the user's OK on the four poses: "It looks great but ill need to see the full animation"):** the references read (above, "Read"). The key
   poses are made by `tools/spider_dig_clips.py` on the burrow clips' machinery (`spider_burrow_clips.py`: the leg
   solver, the palps raised till clear, the parts-in-the-earth check) against the dig's own blocks at each pose's stage
   (`dug_solid(stage)`, the look page's stages as solid ground, swapped in for the burrow's own `solid()`): a body
   pitched about its waist and placed by its jaws (resting on the face) or its waist, the pitch and bend nearest my
   picks that keep it clear, each foot on the nearest hold where its leg is clear and reaches (`find_hold`). The four:
   - **The shallow bite** (trip 2, the pit 4 px deep): head down 55 degrees, its jaws on the pit's floor, its abdomen up
     out of the hole (the reference); legs I on the floor beside the jaws, II on the pit's side walls, III on the ground
     beside the hole, IV on the ground behind; the palps forward along the floor, their tips curled onto it.
   - **The deep bite** (trip 8, the shaft 12 px deep): head down 80 degrees at the shaft's floor, its belly to the west
     wall it came down; legs I on the floor, II, III and IV on the side walls one above the other.
   - **The haul** (trip 8, the shaft through): rear first, 72 degrees, its waist just below the rim and its abdomen out
     over the west lip; the ball under its jaws in the palps, legs I curled round its sides; II and III on the side
     walls, IV back on the ground west of the hole.
   - **The flick** (on the ground, turned to face west): its front raised 20 degrees, the palps thrown up, legs I arched
     forward over its jaws with their tips on the ball's back, the ball just let go 10 px ahead; 7 balls on the ground,
     the 8th in the air.
   `python tools/spider_dig_clips.py check`: all four clear (no part in the earth, every foot within 1 px of its hold,
   the ball clear), at size 1 only (the sizes 0.75 and 1.1 are step 3's, on the clips). The page: the dig's look page
   gained a "Key poses" row (each sets its stage, cuts it open where it is underground, places the spider and the held
   ball, one camera each; a `view=x,y,z,ax,ay,az` link sets any camera, for checking); the held ball is one ball of
   `spider_spoil` (its clod and lump). **A first flick had legs I straight up like a pole to a ball floating too high
   (my own check); remade with their tips on the ball's back.**
3. **The clips (offline).** The staged burrow in the maker, every clip, the checks; the page playing the whole dig at
   speed with the blocks changing at their marks (an artifact). The clip file's size measured.
   **As built (2026-12-05, the user asleep: "Step 3"; every number my pick):** `tools/spider_dig_clips.py` makes 45
   clips on the burrow clips' machinery (`spider_burrow_clips.py`: the profiles and tracks, the leg planner, the palps
   raised till clear), each against its own stage's blocks (`dug_solid`; `at_stage` puts the caller's blocks back when a
   cached step is worked out). `python tools/spider_dig_clips.py bake` makes and checks them all in parallel (about 3
   minutes) into `build/spider_dig/clips.json`, in the burrow frame as the game will hold them, with the ball's path and
   the marks; `seams` checks every join, `sizes` the sizes 0.75 and 1.1, `size` the clip file.
   - **The trips** (13): `dig_down_N` in head first from the dig's stance (shaft_down's own start) to the face: on the
     spot a few steps on and its front tipped down 16 degrees, its jaws on the ground; down the pit and the shaft (1 to
     7) its head held at the bite's pitch (55, 62, 70, then 80 degrees) till its jaws come to the floor; sideways (8 to
     12) along the floor till they come to the face. `dig_bite_N` (1.2 s, two bites, played twice in the mouth's loose
     topsoil and three times below): the jaws one then the other, the body rocking 2.5 degrees and backing off 0.8 px
     between bites, the abdomen swaying, legs I raking back 2.6 px, the palps sweeping in. `dig_up_N`: the take (0.5 s:
     the jaws and palps close round the ball, legs I curl round it, the head lifts 12 degrees off the face, a leg whose
     floor was dug steps to its haul hold; digging sideways legs II step too), then rear first up and out at the carry's
     pace (the way down planned on the next stage's blocks and played backwards), onto the stance.
   - **The flick** (`dig_toss_straight`, `_right`, `_left`, 5.2 s each): turned with the ball (180, 143 or 217
     degrees), the front lowered and the ball drawn in, then thrown up: legs I and the palps kick, the ball let go at
     2.38 s and landing 0.45 s later on its block's middle 2 blocks out (it falls as Minecraft's things fall); legs I
     down, turned back onto the stance. The order straight, right, left, round: 5, 4 and 4 balls.
   - **The ends:** `dig_pluck` (1.6 s, after `dig_down_0` and not before it, as planned: played from the bite's pose
     it needs no walk there and back; the tuft breaks at its `pluck` mark, 0.7 s), `line_mouth` (21.8 s: down head
     first to the shaft's foot, a pause, slowly up rear first at 0.7 of the pace, the spinnerets sweeping; `lined` at
     14.41 s as they pass the mouth's middle), `lay_threads` (29.3 s: a quarter turn, once round the hole at 9 px a
     second on a 38 px circle, its abdomen dipping at each of the 8 blocks, a `thread` mark each, a quarter turn back
     to the hole). Then home on the burrow's own `shaft_down`, `turn_round`, `shaft_up` and `mouth_sit`.
   - **The whole dig** is 6 min 56 s at the game's speed (13 trips from 15 s near the top to 37 s at the bottom, the
     lining and threads 51 s, home 29 s): it fits the 9.6-minute night with 2.6 minutes to spare (the plan guessed 5 to
     6 minutes).
   - **Checked:** at size 1 nothing in the earth but 9 moments of a leg's tip or knee 0.4 to 0.6 px into an edge (the
     check's limit 0.5; a leg IV sliding into the pit past the opening's stepped corner, and a few like it), every
     planted foot on the ground; the ball clear of the earth till it lands; every join within 0.13 degrees but one,
     trip 1's haul into its flick (1.1 degrees of body pitch, 2 of a leg's tip: the haul from the spot is planned on
     the spot's flat blocks; planned on the dug pit its legs II stood in the pit's wall). Found and fixed on the way:
     the take's palps dropped up to 53 degrees in one frame (the bite had raised them clear of the soil the take
     removes; the take now starts from the bite's raised palps); digging sideways legs II stood in the face at the take
     (now they step back with the body: 46 faults gone); the dig's stance, first worked out inside a later trip's
     planning, left stage 1's blocks under that trip's legs (`at_stage`). **At sizes 0.75 and 1.1** the same as the
     burrow's own approved clips: at 1.1 planted feet up to 4 px into the walls, at 0.75 grazes under 1 px (BUGS 591,
     open, with the ways out).
   - **The page** (the artifact "The Spider Digs: the Look", `tools/spider_dig.template.html`,
     `spider_dig_preview.py`): "Play the whole dig" with speeds 1 to 8 times, a time bar, jumps to each trip, the
     lining, the threads and home; the blocks change at the marks (the floor a quarter block on at each take, a ball on
     the spoil as each lands, the lining, the threads one by one), the ball drawn in its jaws and in flight, the tuft
     (the savanna's dry grass, a block tall as the game draws it) till it is plucked; cameras "Follow the spider" (the
     first) and "The whole dig, cut open"; the cut now opens only the columns over the burrow, so the spoil and the
     ground beside it stay. The clips are thinned for the page (keys GeckoLib draws within 0.1 degree and 0.02 px
     dropped): 7.5 MB.
   - **The clip file:** today 16.5 MB on disk. The dig's 45 clips as made (30 keys a second, every bone) add 23.1 MB;
     thinned at 0.1 degree and 0.02 px 10.5 MB; at a quarter degree and 0.05 px (still nothing a player could see at
     the spider's size) 7.8 MB, or 4.1 MB written without the file's indenting spaces. 85% of the keys are the legs'.
     My pick for step 4: thinned at a quarter degree and the whole file written without the spaces (the file would
     come out smaller than today). How long GeckoLib takes to load it is not measured (only the game can).
   - **The silk drawn out (2026-12-05, after the user's "That is perfect" on step 3 and the question "is it possible to
     make the abdomen actually shoot a web effect and it looking good?"; then "add the silk strands for me to judge them
     in the artifact and make 3 variants"):** real tarantulas pull their silk out by touching their long back spinnerets
     down and moving on, never shoot it; the strands are drawn from where the silk sticks to the spinnerets' tips.
     `silk_data()` in `spider_dig_clips.py` (baked with the clips, or alone: `python tools/spider_dig_clips.py silk
     write`) works out, against the stage's blocks, the **beats** (each dab: on the walk round the hole the dip's
     lowest, both tips 0.2 px over the ground; in the shaft each sweep's outermost point of each tip) and where each
     tip's silk sticks then (the wall beside it within 14 px, else the earth under it; 25 and 24 sticks in the shaft,
     8 a side on the ring plus one at the walk's end), and, for the spun-out look, a fan of 3 strands from each tip at
     each beat with where each lands (a ray against the blocks, 34 px at most: 114 in the shaft, 48 on the ring) and
     where its root lies when let go. The page draws them from the spinnerets' tips as drawn (checked headless: the
     drawn tip within 0.34 to 0.5 px of its own stick at every dab, 2.5 to 3.2 px from the other tip's). **The three
     looks** (the Silk row on the page, my picks every number): *fine threads* (a 1-screen-pixel line from each tip,
     sagging 3%, laid straight from dab to dab: how Minecraft draws a fishing line), *silk bands* (a flat see-through
     band 0.045 blocks wide where it lies, narrowing to a quarter at the tip, with fine fibres: drawn as a lead is),
     *spun out* (each fan flies out in 0.18 s, is held to the tip 0.7 s with a quiver, then lies from where the tip let
     it go to where it stuck; glints run along the fresh ones: lines and a glint particle in the game). Laid silk
     stays 5 s, then fades over 2 s as the blocks' own silk takes over. New cameras: "Down the shaft" (the lining from
     above, both walls) and "Follow, ground whole"; "See the lining" and "See the threads" jump straight there at the
     game's speed. **Found and fixed on the way:** the threads' dip was the wrong way (+14 degrees on the abdomen, +8
     on the spinnerets: it lifted the spinnerets 3 px at each block); now -22 and -10, the tips dabbing 0.2 px over
     the ground, the abdomen 3 px clear (`THREAD_DIP`, `THREAD_DAB`; the bake's checks unchanged, 9 grazes as before,
     none on the threads). And the lining's "brushing the walls" was never so: the shaft is 23 px across and the
     sweeps 3 px, the tips 7 to 11 px from the walls (the clip unchanged; the silk is drawn out to them). **The
     user's pick (2026-12-05): "silk bands are the best start putting it in game"** (silk bands go into the game in
     step 4).
4. **The game.** `spider_dig`, `spider_spoil`, the ball held and flung, the dig in `SpiderDen`, the command. Tests
   (`land`): a spawn-egg spider digs a whole burrow in a night and lives in it; the 13 trips step the blocks in order;
   a spoiled dig is filled back; the spoil lands past the silk and crumbles; walkers go round a dig; a spider unloaded
   mid-dig comes back right. Films on the user's go, every camera checked clear first.
   **In four parts (2026-12-05, the user: "start putting it in game"; my split, each built and tested before the next):**
   - **A, the blocks:** `spider_dig` (its three cuts, shapes from the ring's rule, light as the mouth's, the guard kept
     over it, broken it fills the whole dig back), `spider_spoil` (1 to 5 balls, a random quarter turn a block, needs
     ground, crumbles a ball about every 2 game days), the stage table (`SpiderDig`: the blocks each of the 16 stages
     leaves, the stage read back from the blocks, stage 15 exactly `SpiderBurrow.lay`'s), and `/antcolonies spider dig
     [stage]` laying a dig at the player's feet (the blocks and the spoil; no spider yet). Tests: the models against the
     shapes; every stage laid and read back; a dig broken is filled back; the spoil crumbles and needs ground.
     **As built (2026-12-05, `claude/spider-dig-poses`):** `block/burrow/SpiderDigBlock` (cut `top_grass`, `top` or
     `side`, depth 1 to 4 quarter blocks, a side cut's open way; its shape from `SpiderBurrowRing.dugHeight`, the one
     rule both the models and the shapes are checked against, `SpiderDigModelsTest`), `SpiderSpoilBlock` (balls 1 to 5,
     `CRUMBLE` 35: one random tick in 35 takes a ball, about one every 2 game days, my pick), `animal/SpiderDig` (the
     stage table: `mouthAt`, `shaftAt`, `roomAt`; `stage` reads it back, 15 when any thread lies round the mouth (a
     lined mouth with none is 14, as is a burrow whose threads were all broken); `lay` puts any stage, the mouth first, since a finished mouth replaced ends its
     burrow; `spoilAt` and `ballsOn`, the balls in the page's order, middle, right, left, 5 at most a block; `addBall`
     for part B; `spoiled` fills a broken dig back from the bottom up). The finished shaft under a dig's mouth not yet
     lined fills the dig back when broken (`SpiderBurrowShaftBlock`); the guard comes back over a dig's mouth as over a
     finished one. `/antcolonies spider dig` steps the dig under your feet on a stage each time (the chamber the way you
     face; `dig <0..15>` lays a stage, 0 the plain spot again; `force`; `dig <pos> <facing> <stage>`). Tests
     `SpiderDigTests` (`land`): every stage in order, back down and jumping, the chamber east and north (the blocks,
     the guard, the balls, the silk, the hole's floor and the chamber's face where the stage puts them); a dig broken by
     its mouth, shaft, chamber or finished shaft filled back; the balls bury a tuft, crumble and need ground.
   - **B, the clips into the game:** the 45 clips into the spider's clip file (thinned at a quarter degree, the file
     written without its indenting spaces), the ball's holds entry, the dig played in `SpiderDen` from the command's
     dig: the blocks stepping at the marks, the ball held and flown, the spoil gaining balls, the bites' bits and
     sounds, the tuft plucked, home at the end on a laid burrow.
     **As built (2026-12-05, `claude/spider-dig-clips-8cfd11`):** `python tools/spider_dig_clips.py game` puts the 45
     baked clips into the spider's clip file, thinned at a quarter degree and 0.05 px, each with its place note at 0
     and its marks (`take` on each haul, `flick` and `land` on the tosses, `bite_1` and `bite_2`, `pluck`, `lined`,
     `thread_1` to `thread_8`, the threads' marks at their blocks' middles), the bites looping and the rest held on
     their last frame; the spider's file is now written without indenting spaces by every tool that writes it
     (`model_parts.dump_json`, its `COMPACT` list; Neon's maker keeps the dig clips, `MADE_ELSEWHERE`): 15.7 MB with 70
     clips before, 9.9 MB with 115 now. **Measured:** GeckoLib reads the whole file in 0.58 s (the JSON 0.35 s, its
     clips 0.23 s; the old file 0.34 s), once as the game loads (`SpiderDigClipsTest`). The tool checks the marks'
     frame against the page before it writes (the ball 0.00 px from its baked path) and refreshes the spider's duet
     table, fingerprinted on the whole clip file. The ball held: the holds file's `ball` (its middle in the body
     bone's frame), drawn by `client/KingBaboonSpiderRenderer` from the haul's take to the flick as its own block
     model (`block/spider_soil_ball`, one ball of the spoil's clod and lump, `tools/spider_burrow_blocks.py`), at the
     spider's size; then flown from the flick mark to the land mark as Minecraft's things fall (16 blocks a second
     squared, as the clips made it), tumbling once over (my pick). The dig: `animal/SpiderDigging` in the den (its own
     kind `SpiderDen.DIG`), each clip handed straight on to the next with no blend (`SpiderDen.join`, synced so the
     players' side draws no blend either), the order and the blocks as written in its class comment: the tuft plucked
     only where one stands, bites twice in the mouth's topsoil and three times below (my pick), the floor down a
     quarter block at each take (`SpiderDig.step`, quiet), the ball counted onto its spoil block as it lands, the
     mouth lined at `lined`, a thread at each thread mark (`SpiderDig.thread`), then home down its shaft and living
     there as any spider in its burrow (resting by day, up at dusk; a dig night is not a hunting night). Bites: a few
     bits of the dug block at the jaws and the rooted dirt's scrape, pitched up and soft; a landing: a puff of earth
     and the gravel's tap (my picks). Its blocks are looked over every second: found not as its clip left them (a dig
     broken), it stops and is out where it is. Saved mid-dig it comes back where it was in its clip (the den's own
     saving), not at the rim as the plan first said: the marks already passed are not passed again. **Found and fixed
     on the way:** part A's spoil order was mirrored (the right flick's ball counted onto the left block):
     `SpiderDig.SPOIL_ORDER` is now middle, the chamber's clockwise side, then the other, and a test holds every
     flick's landing to its block. **The command** (my pick, as the brief offered): `/antcolonies spider dig start
     [force]` puts a grown spider at the spot under your feet (its chamber the way you face) to dig from the stage
     the blocks show, at any hour; `dig <pos> <facing> start` for the films. Tests `SpiderDigTests` (`land`): the
     marks on their blocks (each flick's landing on its ball's spoil block, the 8 threads on 8 blocks round the
     mouth, the chamber east and north); a whole dig from a plain spot with a tuft at 8 times the pace (every clip in
     the page's order, the stage up by one at each haul's take, the lining's and the threads' marks, the balls on
     their blocks going down each trip, ending a whole burrow, the spider resting in its chamber); a dig taken up at
     stage 11; a dig broken under it. JUnit `SpiderDigClipsTest`: the 45 clips read as GeckoLib reads them, their
     place notes, loops and marks, and the file's load time. **Checked offline** (`clip_check.py king_baboon_spider
     "dig_*" line_mouth lay_threads`, which judges them on flat land, so its feet-over-the-ground flags are the hole's
     and legs I curled round the ball): the threads' clip spun the whole spider round twice (8.4 and 20.95 s: the bake
     writes the root's yaw from -180 to 180 each frame, which the page's whole frames never show, but the game draws
     straight lines between keys), now written unwrapped in the game's copy (`root_unwrapped`, the worst part move
     35.9 px to 2.9); the bake's own leg snaps (one leg switching its bend between two frames, `dig_down_1` leg L2 10
     px the worst) are BUGS 592, to mend in the maker; every hand-on between clips meets within 0.6 degrees but one,
     the first haul's end and the straight flick's start, 2 degrees on one foot.
     The `land` run (6 servers): the four new dig tests passed (the whole dig 21 s); the rest known (BUGS 539, 532,
     572, a line each).
   - **C, the silk bands:** the silk's sticks as marks in the clips, drawn by the spider's renderer from its spinnerets
     as on the page.
   - **D, the dig's life:** a spider with no burrow picks a site at dusk and digs; a spoiled dig, a threat, an unloaded
     spider; the rest of the tests; films on the user's go.
5. **(An addition, say no if not wanted.) Mending the threads:** a burrow whose silk was broken gets its threads laid
   again at the next dusk with `lay_threads`.

## The game balancer's check

- **Time:** 13 trips of 12 to 30 s, the lining and threads: about 5 to 6 real minutes of a 9.6-minute night (18:00 to
  5:30). It fits one night with room for a few interruptions; a real spider is slower (unknown how much).
- **Spoil:** 13 balls over 3 blocks, at most 5 a block: a visible fan, never a mound. Real spoil is far more (a 1-block
  chamber is a lot of soil); 13 balls stand for it.
- **Who digs:** only spiders with no burrow. New land lays its spiders in whole burrows, so most players see a dig only
  when they set a spider down or break a burrow, which is when they want to see it.
- **The flick's reach:** from where it stands on the silk (its head about 0.8 to 1.2 blocks from the hole's middle after
  the turn) a flick of about a block lands the balls 2 blocks out, past the silk ring (1 block round the hole), so spoil
  and silk never share a block.
- **Server:** one search a dusk, one block change a trip, a few particles: next to nothing beside the den's own watch.
- **Against the hunt:** a dig night is not a hunting night; it never starves, so nothing changes in the insects' balance.

## Unknowns (said plainly)

- How a real king baboon gets its load out (turning round or backing up) and how long it takes: not found.
- Whether its balls of soil are bound with silk: shown on wolf spiders, not on tarantulas.
- The clip file's growth and whether GeckoLib's one file a model holds it well: measured in step 3.
