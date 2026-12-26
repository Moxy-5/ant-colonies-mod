# Walking through half-size tunnels (piece 5 of `half-tunnels.md`)

For the builder of the walking. Nothing here is built. Paths are under `framework/src/main/java/com/antcolonies/` unless they say otherwise; line numbers are those of commit 825c2837f.

How sure each thing is: **[read]** I read it in the code there. **[measured]** I ran a small program on paper data, or an earlier note measured it. **[supposed]** my reasoning, not tried. **[pick]** a free choice, change it if it plays badly.

## The short version

- **An insect in a tunnel is a point that walks over "spots".** A spot is a free place of 2 by 2 by 2 cubes (8 px each way), named by its lowest corner cube, and it may reach over into the next block. Two spots are neighbours when they lie one cube apart, straight or slantwise.
- **The route planner still takes about one step a block.** All spots of one block that hang together are one **way**. The planner goes from way to way; the exact line inside is worked out from the spots, only for the few blocks ahead.
- This grows out of `Channel` as asked: a way takes the place of "in the channel" in `Foothold`. But only the way of writing it down grows out of it. The motion, the meeting, the openings and the turning are mostly new (see the last section).
- **Biggest risk:** the point the server moves and the body the client draws drifting apart in bends and at shaft ends, at the game's speed. The next: insects dropping out at openings that are not in the middle of a face.

## 1. Where a tunnel lies in a block

### What does not work
- *One place a block, as a channel has* (`nav/Channel.java:18-49`: the middle, floor 5 px, 6 px wide) **[read]**: two tunnels may pass one block, at floor 0 and floor 3, and slopes have no middle.
- *Every spot a step of the planner*: a straight tunnel of 100 blocks takes 399 steps instead of 100 **[measured]**. A search stops at 6,000 steps (`nav/AntPathFinder.java:77`), and walks that did find their way have used 5,948 of them (`docs/reviews/full/round-02-legs.md`, R2-16). There is no room for four times as many.
- *Cutting the spots at the block's border* (my own first idea): it loses the slopes and every tunnel at floor 3, because their blocks often hold no whole spot of their own **[measured on `CubeShape`]**.

### What works
```
spot  = lowest corner cube (0..63, the same index as CubeMask) of a free 2x2x2; it belongs to the block of that corner
free(block) = 64 bits, one for each corner. Needs the cubes of the block and of its 7 neighbours toward +x, +y, +z
way   = spots of one block joined by steps of one cube along one or two axes (never all three)
link  = a way's spot and another block's spot one such step apart: 6 neighbours over a face, 12 over an edge
```
`free` is a few shifts and ANDs: `a & shiftX(a)`, that with itself shifted along z, that along y. In `CubeGround`, open air is EMPTY and anything not loaded is FULL, so a spot can stick out of a mouth into a room and never needs a chunk.

**[measured]** with the `CubeRules` and `CubeShape` of `claude/fit-rules-3ab1eb` (commit 32877f81a, a draft), on straight + gentle slope, steep slope, shaft or bend + straight, 4 directions, 4 floor heights, 64 cases:
- every case is connected from end to end, and no block has more than one way;
- a gentle climb of one block takes 6 to 7 planner steps with the straight pieces beside it, a steep one of two blocks 6 to 8, a shaft of two blocks 6 to 7;
- slopes cross a block's *edge* in some directions and floors. Without the 12 edge links those slopes are dead ends.
- Two tunnels crossing in one block at floors 0 and 3: 2 ways. At floors 0 and 2: 1 way, they really join there. 20,000 blocks dug at random: 1 to 7 ways, 97 in a hundred have 4 at most.

So: **one way is normal, two is a crossing; keep the four largest and drop the rest [pick].** The program is in the shared notes folder, `walking-scout/W.java`; its cases make a good unit test.

### Written down
- `Foothold(cell, surface, inChannel)` (`nav/Foothold.java:15`) becomes `Foothold(cell, surface, spot)`: `-1` no tunnel, `0..63` a way, called by its lowest spot, `64` today's old channel. `isChannel()` stays and means "spot is not -1", so most callers do not change. Surface stays DOWN in a tunnel, as now.
- `cell` is the block of the spot's corner, **not** the block her middle is in. In a floor-3 tunnel these differ. Whoever turns a position into a foothold (`currentFoothold`, `nav/AntNavigator.java:2419-2468`) must go by the spot.
- Saved: `HoldChannel` (`entity/AbstractAntEntity.java:3078-3118`) stays; add `HoldSpot`. An old save with `HoldChannel` true and no spot is 64. On loading, find the way that holds the saved spot, not the number itself: digging nearby may have given the way another lowest spot. Same at `savanna/.../colony/HiddenTrips.java:516,540`.
- Old channels (termite mounds, spires, mouths, mud casts) stay as they are. A link between a way and an old channel is one more case; do it when the termites get cubes, not before.
- A step counts only where the insect's drawn-in body is at most 4 px wide and high (one new number for each species' size: "tunnel width"). A bigger one has no ways at all.

### One rule for "can she walk there"
`CubeRules.fits` and `joined` are the wrong question for walking, in two ways **[measured]**:
1. A body up to 4 px passes a hole of a single cube by `joined`. Every film was measured in 8 by 8 px; in 4 px she cannot bend.
2. A body over 4 px both ways (5 by 5 px, what a load may well come to) is **refused on both slopes and let through the shaft** (at three of the four floor heights). The films say the load does pass the slopes (`docs/reviews/half-tunnels-answer-to-astra.md`, fourth and fifth round). Used for a rescuer, it would send her up the shaft and never up the slope: the opposite of what is wanted.

So put `free`, `ways` and `links` in the `cubes` package as plain maths (`Spots`), and let digging ask the same class when it wants to know whether a tunnel can be walked. `fits`/`joined` stay for "does this thing pass this hole".

### What a search costs
| | today | with ways |
|---|---|---|
| Steps, 100 blocks of tunnel | 100 (channel); a gallery of whole blocks offers up to 4 surfaces a block | about 100; slopes about 1.5 a block |
| Outdoors and in rooms | as is | the same steps, but one more question: "is that block a cube block with a door here" |
| Search that fails in a closed nest of 600 blocks | up to 2,400 footholds | about 600 to 900 |
| Time a step | 2.2 µs open ground, 6 to 9.5 µs in the termite test (R2-16, R2-17) | [supposed] about the same, 3 to 8 µs |

The time is **[supposed]**. My plain, unpolished `free` + `ways` took 4.4 µs a block **[measured]**; written with bit shifts it should be well under 1 µs. The real cost is reading the cubes of the blocks around, so:
- `nav/SearchMemo.java` must remember the cubes and the ways of each block for the length of one search. Its packed int has 6 bits for the channel's sides and no room for this: give it a second map.
- Look only at neighbours the way touches: a straight tunnel asks 2, not 18.
- If the cubes sit in a block entity, reading them is a map look-up in the chunk. Measure this first with 100 insects; if slow, keep the ways ready on the block entity and drop them when `free` could have changed (this block or its +x, +y, +z neighbours: the stamps of section 5 tell).
- No second, coarser network of junctions for now. It is the cure if nests of several thousand blocks fail, and would be a system to keep right.

## 2. The steps

| Step | Today **[read]** | To do |
|---|---|---|
| Straight | `CRAWL_CHANNEL` (`nav/StepKind.java:43`), `crawlChannel` (`nav/AntNavigator.java:2133`) from middle to middle | follow the line of section 3 |
| Bend | the same step twice, with a sharp corner | same line, rounded |
| Gentle, steep slope | none in a channel | no new motion: the line rises. New kinds `CRAWL_SLOPE`, `CRAWL_STEEP`, so costs can tell them apart (`StepCosts` sees only from, to, kind; `AntPathFinder.java:113-128`) |
| Shaft | `CRAWL_CHANNEL` going up, holding a wall | `CRAWL_SHAFT`; which wall: below |
| In and out of a room | `INTO_CHANNEL` 48, `OUT_OF_CHANNEL` 50, only through the middle of a face; `goUnder` only from a floor (1174) | through a door anywhere in the face |
| Onto and off a wall | `ONTO_WALL`, `OFF_WALL` and in/out from a wall or ceiling exist | the same doors |

**How to tell them apart** (settle it with unit tests on `CubeShape`) **[pick]**: a way with a step straight up or down is a shaft; one with only slanting steps is steep; slanting and level, gentle; only level, level. The kind of a step is the harder of the way it enters and the link it crosses.

**A door** is a spot of the way from which one cube further lies a free spot whose cell is open (`isOpen`). It holds on all six sides alike, and gives the exact point where she comes out.

**These assume the hole is in the middle of the block and must take the door's point instead [read]:** `holeUnder` 1422, `roundHoles` 1435, `channelPoint` 2097, `channelWallOffset` 2112, `intoChannel` 2157, `outOfChannel` 2221, `inSideArm` 2475, `besideOpening` 2842, `ceilingPoint` 2872, all in `AntNavigator`. This is the largest single lump of work in the piece.

**Missing cubes also spoil the ordinary floor.** `LevelCellMap.isSolidFace` (62-71) wants a full sturdy face and `lowTop` (122-140) one full-width box **[read]**, so the moment one cube is gone the block stops being a floor, wall or ceiling for everybody: insects outside, and every other animal's path is Minecraft's own business. **[pick]** a face still holds an insect if at least 12 of its 16 squares are soil and the hole is a door or smaller than a spot; `roundHoles` then walks round it. Below that, the cell has no foothold on that side.

**Which wall in a shaft [supposed]:** the wall under the tunnel she leaves by, so that at the top she comes over the edge onto its floor. That is what the films show, with foot and head on opposite sides. Foot and head on the *same* side, or at right angles, are not filmed. Until they are, dig only opposite ones.

**Digging rules this asks for:** rooms in whole blocks (a room made of half-dug blocks is walked like a tunnel, along its soil); no 4 px passages counted as walkable. Any floor height is fine for walking.

## 3. How the body lies in it

**The server owns one point and one line.** The point is her waist. The line, a new pure class `SpotLine`:
1. Take the ways of the current step and the next two or three from the route.
2. Search the spots of those ways only (a handful each) from her spot to the door or the last way.
3. Join the middles of the spots; drop those in a straight row; round each corner. `tools/tunnel_walks.py` (`Way`) rounds with a radius of 5.5 px.
4. The height is the floor under the spot, or the shaft wall she holds, not the spot's middle.

She moves along it by distance walked. The box of a Matabele (18 mm: 0.255 blocks = 4.1 px wide **[read: 0.4 × 0.3 times the scale]**) stays in the soil-free 8 px in a rounded bend: 2.04 + 1.38 = 3.4 of 4 px **[worked out]**. `moveAttached` (2570) goes through Minecraft's collision, so a line that cuts a step's corner will stop her. The films cut it by 0.35 px. Try it first; if she catches, tunnels move her without collision, as the line is already known to be free **[supposed]**.

**The client draws the train from the same line.** Today `entity/body/Spine.java` only looks back along the path walked, and bends 25° sideways and 60° up and down **[read]**; the films need the neck to 60° and the waist to 75°, and the *head turns before the waist gets there*. So the client has to know a little of the way ahead. It knows the cubes, since it draws them. Send one new synced int:

| Bits | |
|---|---|
| 15 | the waist's spot, each axis modulo 32 cubes |
| 9 | the spot about 12 px ahead, seen from it (-4 to 3 each axis) |
| 2 | lane: middle, left, right |
| 1 + 1 | walking backwards; turning round |

The client runs the same `SpotLine` between the two and lays chest, head and gaster on it as `Planted.line` in the film tool does (chest toward 6 units ahead, head toward 13 ahead, gaster 9 behind; units of the model). The pose flags byte has 2 bits left (`AbstractAntEntity.java:204-209`), too few.

| Legs layer (server) | Drawing (client) |
|---|---|
| where the waist is, how fast, which spot is next | chest, head and gaster on the line |
| which wall in a shaft | rolling and pitching onto it |
| who waits, backs up, turns, and which lane | the side step of a lane (1.95 px), feelers meeting |
| the load and the pace for it | the hold, neck 10° up or 20° down at a shaft's ends |
| nothing about legs | legs drawn in, feet on real spots |

- **A lane is drawing only.** Side step 1.95 + half a box 2.04 = 3.99 of 4 px: too tight for collision.
- **`turnBody` and `overAnEdge`** (2784, 2889) are off in channels today; in cube tunnels the line replaces them.
- **Backing up:** `faceTheWayItGoes` (2608) turns her to where she moves, so it must obey the "backwards" bit.
- **Turning round:** 3 s, 60 ticks. The server keeps the waist nearly still and sets the bit; the client plays the U-shaped line of `turning()` (radius 1.9 px). The ticks of a turn count as held, not as stuck. It needs about a block of straight tunnel, a junction or a room **[from the film: 14 px of line]**; elsewhere she walks backwards to such a place. For a way back of under two blocks she just walks backwards **[pick]**.
- **Pace:** a Matabele in a channel goes 0.2275 × 0.24 blocks a tick, **17.5 px a second**. The films were checked at 5.5 to 6.5. At the game's pace every bend happens almost three times as fast as anybody has seen it. **[pick]** 10 px a second straight, 6 in bends and at shaft ends, and look at it early. It makes a trip through a big nest longer; a nest's food income will feel it.

## 4. Two of them meet

**Today nothing happens [read]:** `Crowd` holds floors only, `noteInCrowd` (1483) leaves out everybody in a channel or on a wall, and they walk through each other.

**New: `TunnelCrowd`**, beside `Crowd`, one for each world, rebuilt each tick the same way: way → who is in it, going where, rank, tight width. She looks two ways ahead on her own route. Only nestmates; a foe is a fight and `fight/HeldCells.java`. Note that `LevelCellMap.channelSides` (88-94) does not ask `HeldCells.barred`, only `isOpen` does (49): **ways must ask it too**, or a soldier plugging a tunnel stops nobody.

**Can they pass?** On a straight piece, when their tight widths add up to at most 7.4 px: two of the biggest have 0.6 px left **[measured]**. In a bend, at a slope or shaft end, at most 7.0 **[pick]**; two of the biggest touch there. Two of the biggest and two loaded ones never pass in a bend. A junction or room always works.

**Who gives way**, first rule that decides:
1. Rank: carrying a wounded nestmate 2, any other load 1, nothing 0. Lower rank gives way.
2. The one with the shorter safe way back to a passing place. Counted along the way she came, up to 8 blocks; a place that others behind her fill does not count.
3. The lower stable id (the UUID, not the entity number, which changes at every load) goes first.

If the one who should give way has no way back, the other does. Then:
- They stop 1.5 px apart, feelers meet for about 15 ticks **[pick]**, one backs up.
- **Decide once and keep it** until they are two ways apart. The way back changes with every step backwards; deciding again each tick would make them dance.
- Whoever stands behind the one backing up is told to back up too, with the rank of the one pressing.

**Nobody stuck for ever.** Ticks held by the crowd do not count toward "stuck" (`AntNavigator.java:1111`) **[read]**, so waiting needs a clock of its own that no rule can stop. After 100 ticks in one meeting **[pick]** the two walk through each other, drawn in their lanes. Outdoors `steer` (1573-1653) has the same last resort after 30 to 40 ticks. A ring of three that wait for each other is caught by the same clock. Count how often it runs out and log it; often means the rules are wrong, not the clock.

## 5. Hearing that the ground changed

**The hook.** All block changes of a finished chunk go through `LevelChunk.setBlockState(BlockPos, BlockState, boolean)`; inside, line 249 of NeoForge 21.1.256's source, `levelchunksection.setBlockState(j, k, l, state)` returns the state that was there **[read]**. Wrap that one call with `@WrapOperation` (MixinExtras, used the same way in `mixin/OwnCellsMixin.java`):

```
old = original.call(...)
if (old != state && level is a ServerLevel) GroundStamps.touch(chunk, section, now)   // nothing else
```
- Do not hook the end of the method: it returns null on some ways out although the block did change (279-280) **[read]**.
- `old != state` is Minecraft's own test for "nothing changed" (250), so a write that leaves the state as it was costs one comparison.
- Copy `require = 1` from `mixin/PlainSectionMixin.java`. The mixin file says `required: false` and `defaultRequire: 0`, so without it a hook that no longer fits is dropped **without a word**.
- World making before the chunk is finished does not matter, nobody has a route there. `/fill`, structures, pistons, explosions, water, growth and NeoForge's placement snapshots all come through here **[read, for the callers I looked through; not run]**.
- It also moves for things that are no ground change, such as soil drying. Harmless, see below; measure how often.

**The mark** is one number for each section (16×16×16), kept on the chunk object: a counter for the whole server that only grows. No list, no look-up of who cares, no neighbour.
- `dig()` changes cubes without changing the block state, so it calls the same `touch`. So do filling and repair. This is Astra's "one method marks areas".
- A chunk that unloads takes its marks along; when it comes back its sections start with a fresh, higher number, which reads as "changed". Right, since nobody knows.
- `version(area)` for `dig()` is the highest mark of the sections the area touches.

**Borders are the reader's business.** A route keeps the highest mark of all sections its cells touch, *grown by one block each way*, because a spot reaches into the next block. Sections that are not loaded are left out. So the writer never needs to look over a border, and no neighbour is ever loaded.

**How cached routes hear of it: they ask.** At each new step, and at most once a second while waiting **[pick]**, the navigator compares its number. Higher: run `AntPathFinder.whatChanged` (750-789) over the steps left that lie in the changed sections, at most 16 steps a tick, and `replan` only if one is broken. Drying soil therefore costs a short check, never a search. Today only the current step is checked, every tick (1080) **[read]**. **Keep that check**: it is what keeps her out of trouble, the marks only let her know sooner. If the hook ever fails, she still finds out at the hole.

`whatChanged` needs the new kinds: is the recorded spot still free, and still linked with the next one.

## 6. What a route costs

**Costs of a step** (`AntPathFinder.java:65-91`: today a channel block 1.0, up or down 1.1): level 1.0, gentle 1.0 a block it crosses, steep 1.2, shaft 1.3, door 1.0 **[pick]**. A link over an edge crosses two blocks, so it costs at least 2, or the planner's estimate (blocks in x + y + z) is too high and it may miss the best way.

**A carrier of a wounded one** adds: steep +1, shaft +4 a block **[pick]**. It goes in `AbstractAntEntity.walkHabits()` (2426-2434), joined with the mouth habit by `StepCosts.and`. Three traps **[read]**:
- *Keep it small and finite.* A shaft of 2 blocks is then worth a detour of 8. With 12 a step an earlier trial ran into the 6,000 cap, 4 passed (R2-18). And a ban would first search everything, fail and search again without habits (`AntNavigator.java:720-733`), every 40 ticks, since `entity/goal/RescueGoal.java:199-222` asks for the way that often. In a nest with only a shaft that is every rescue.
- The navigator takes *any* extra cost as "a habit spoke" and is ready to drop the habits. Only an infinite one should count.
- `walkHabits` hands back `NONE` and others compare by identity; joining must keep `NONE` when both are.

**"Does not fit" is not a cost.** It belongs in the map the search walks on: `LevelCellMap`'s ways, made for this insect with what she carries now, and through it `Foothold.isValid` (65-81). The first search, the one without habits and `whatChanged` all use that map, so nothing can drop it. Two details:
- For the carrier of a wounded one, the block at a shaft's foot or head counts only if the wider cut (`CubeShape.shaft`, 16 cubes in all) is dug.
- The way she stands in is always valid as a start, load or not. Otherwise picking somebody up in an old shaft would leave her without any start.

**Does picking up a wounded one in a raid column start a new walk? Yes [read].** `savanna/.../entity/goal/MatabeleRaidGoal.java` stops the navigator at 179, `column.pickUp` at 181 (→ `savanna/.../colony/Raid.java:2279, 2313-2347` → `pickUpHurt`), sets `walkingTo = null` at 185; the next order calls `moveTo`, which asks `walkHabits` again (`AntNavigator.java:469-495`) with the load on. `RescueGoal` stops at 169, picks up at 182, then walks. `pickUpHurt` itself (1313-1324) stops only the hurt one's legs, so **any new caller must stop the rescuer's walk itself**. Safest: do it inside `pickUpHurt` and `setDownHurt`.
The costs choose the way inside a hop, not the raid's trail. Fine: the trail is outdoors.

## 7. When the tunnel changes round her

| What | Now **[read]** | To do |
|---|---|---|
| A block of her way changes, she walks | the current step fails, `replan`, 3 tries (1004) | the same with the new checks |
| She stands idle and her spot is filled | `hold` (1374-1397) lets go; she falls or sits in soil. Nothing gets her out: `startsBeside` (778) only helps a new walk | `hold` looks for the nearest free spot or foothold within 2 blocks and climbs there, soil or no soil in between. None: she is buried, and Minecraft's in-wall damage applies (`Entity.isInWall`) |
| A player fills it | the same | the same. Being buried alive is right; vanishing or popping onto the roof is not |
| A player breaks the block | no way there any more, she is in the open | hold a wall or fall, as today |
| Water | channels know no water | cube blocks take no water **[pick]**, water stops at them like at a wall. **The block must say `forceSolidOn()`**: a block whose shape depends on stored cubes (`dynamicShape`) otherwise counts as not solid (`BlockBehaviour.calculateSolid`, 535-551), and `FlowingFluid.canHoldFluid` (407-425) then lets a stream wash it away, nest and all **[read]**. Test it once. The day floods are wanted, the wet spots close and she is driven upward |
| Chunk unloads with her in it | cell, surface, channel and heading saved | plus the spot. While unloaded the block counts as solid; `colony/LandReady.java` already keeps a walk from asking for it |
| Chunk unloads ahead of her | the next step is not valid, replan | the same. Nobody waits in a tunnel for a chunk: she gives the walk up |
| The dug half of a two-cube bite | | a way closes only when a spot does; loose cubes change nothing |

A meeting ends at once when either way changes: both forget the agreement and look again.

**Hidden trips** (`nav/HiddenWays.java`, `savanna/.../colony/HiddenTrips.java:149-175`) let termites skip the walk where nobody sees them. They know foraging-tunnel cells and end on floors **[read]**. In half-size tunnels every termite would be a real walker again. Before piece 7 turns cubes on for termites, hidden trips must know ways, or a big nest gets slower than today.

## 8. Building it

Each step ends in a green build and something to see. 1 to 3 need the cube block and the `cubes` package.

1. **`Spots`** in `cubes`: free, ways, links, doors, kind of a way. Plain maths, unit tests on every `CubeShape` in all directions and floors (as in the scout's program), and random blocks against a slow, simple version.
2. **First thing to try in the game.** `Foothold.spot`, ways in `LevelCellMap` and `SearchMemo`, the straight and the bend, `SpotLine` on the server, the two doors. One test command lays a bank of cube soil, 6 blocks long, with one tunnel at floor 0, one bend and a mouth at each end, and sends the nearest Matabele through. No slope, no meeting, still the old drawing. It answers the two questions everything hangs on: does the point run clean at the game's pace, and does she get in and out.
3. **The drawing:** the synced int, chest, head and gaster on the line, legs drawn in (piece 1). Watch it at half and full pace before going on.
4. **Doors anywhere** in a face, from floors, walls and ceilings; faces with cubes missing.
5. **Slopes, then shafts**, with the new kinds and the wall choice.
6. **Meeting**, with backing up, turning and the clock.
7. **The marks**, and routes that ask. (Can be built by somebody else at the same time: it touches a mixin, one new class and one call in the navigator.)
8. **Costs and room for the rescuer**, new walk on pick-up.
9. **Hidden trips** through ways. Then measure 100 insects.

**Unit tests** (free, many): `Spots`, `SpotLine`, and the planner on a made-up map next to the existing `AntPathFinderTest`: steep against shaft for a carrier, two ways in one block that must not leak into each other, a closed nest that must fail cheaply.

**Game tests**, category `legs`, four:
- one goes in at a door, round a bend, up a slope and a shaft, and comes out;
- two of the biggest meet in a bend and both arrive;
- a tunnel filled ahead of her: she takes the other way; and one saved and loaded inside a shaft goes on;
- a carrier takes the slope where there are both, and the shaft where there is only that.

**The three likeliest ways it goes wrong**
1. **The point and the picture part company.** The body bends over an edge in a third of a second and the game walks almost three times as fast as the films. Signs: head in the soil at bends, jerks at shaft ends. That is why step 3 comes before slopes.
2. **Insects dropped at openings.** Nine places in the navigator think a hole is in the middle, and a block that lost a cube stops being a floor. This corner has already made bugs 135, 144 and 156. Signs: insects falling out of mouths, standing before a hole, "nothing to hold".
3. **Searches that run out.** 6,000 steps are nearly used up today. Tunnels add a question to every step beside a cube block, and one failed search costs as much as dozens of good ones. Signs: "no route" in big nests, slow ticks. Measure at step 2 and at step 9.

## Open bugs that touch this
From `docs/BUGS.md` and the review of the legs: 176 (a carried one on walls: `positionRider` is flat only), 306, 361 and 548 (raiders and a soldier "no route" in galleries), R2-6 (which wall of a channel she holds is not saved), R2-12 (a sideways crawl that ends over an opening), R2-15, R2-16, R2-18, R2-23, R2-29.
**Fights in tunnels are not in this plan.** `standsToFight` (`AbstractAntEntity.java:1625`) wants a floor and solid ground under her, so in a tunnel nobody fights. Astra and the starter must decide that before colonies live there.

## What speaks against the starting idea
- **The termite galleries do not use `Channel` today.** They are whole blocks, walked on floors and walls. Channels are only in mound tunnel blocks, spires, mouths and mud casts, and only the termite worker fits (tag `fits_termite_tunnels`) **[read]**. There is less proven ground to grow from than it sounds.
- **A channel has no bend, no slope, no meeting and no turning,** and its hole is always in the middle. What grows out of it is the one-step-a-block planner, the hold and the saving.
- **"A corner or the middle of a block" is not how it comes out.** The draft shapes always run through the middle, at one of four heights, and reach over into the next block above. The place has to be counted over block borders; a list of places inside a block cannot hold it.
- **`fits` and `joined` cannot be the walking rule** as drafted, see section 1.

## Not known yet
Two loaded ones meeting in a tunnel; a shaft whose foot and head are not opposite; a rescuer of the same size; the steep slope with a wounded one; the Matabele queen (too big for any way?); how much soil drying moves the marks; what reading cubes costs with a hundred insects.
