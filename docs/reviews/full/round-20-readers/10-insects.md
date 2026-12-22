# Round 20, reader 10: the small insects

Read line by line: the dragonfly, cicada, field cricket, armored ground cricket, rhinoceros beetle, sun beetle, Picasso
shield bug, savanna locust and fly cloud; the code they share (`SmallCreature` with its movement, bushes, body placing and
legs, `PreyInsect`, `PreyFlier`, `BeetleFlight`, `HoverFlight`, `SingingInsect`, `SongHours`, `InsectStock`, `Wariness`);
their spawn groups, spawn files, life files and tags; the players' side (`InsectVoices`, `FlySwarm`, `FlyBuzzSound`,
`FlyCloudRenderer`, the insects' drawing); `RemainsEntity` as the crickets use it. Minecraft's own code was looked up for
collision, knockback, boats, despawning and route finding. Nothing was run.

Four small findings, no A or B. The first read's fixes R16-1, R16-7 and R16-8 are whole.

### 1 (C, proven): a cicada with no other tree to fly to squawks again and again, about once a second, while you are at its trunk

**In play:** you walk about or build round a lone tree (common in the open savanna). A cicada low on the trunk gives its
frightened squawk, stays where it is, and squawks again about every 15 to 19 ticks (just under a second), until you step
away or stand quite still for 10 seconds.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:252-260` (`after`), `:549-579` (`watch`),
`:661-669` (`burstOff`), `:700-722` (`flyTo`)
**Proof:** (1) `watch` runs every 4 ticks; a minded player within 1.2 blocks (0.5 crouching) goes to `burstOff(..., true)`.
(2) `burstOff` looks for bark 8 to 20 blocks off; with none, `flight` stays null, but the squawk is still played (volume
0.7) and the squawk clip started. (3) The clip played out (0.55 s and its blend), `after(SQUAWK)` gives calm as there is no
flight. (4) The next `watch` finds the same player at the same place: back to (1). Nothing remembers that it just squawked.
`Wariness` only lets the player be after 200 ticks within 0.3 blocks of one spot. It needs a cicada within 1.2 blocks of
your body, so one of the lowest of the 2 to 8 blocks up it sits at, and no living tree with a way to it 8 to 20 blocks off.
**Tried to refute:** the comment at 667 says it "squawks and stays" with nowhere to go, so one squawk is meant; no plan
speaks of repeating it. The other answer to a player (round the trunk, out of sight) is never reached, as it comes after
the 1.2-block test. The search itself is cheap (one look a column), so this is heard, not a slowdown.
**Fix:** when no flight was found, remember it for some seconds: in that time no squawk and no search, and it goes round
the trunk as it does at 2.5 blocks. Plays the same but for the repeats.

### 2 (C, likely): a cicada killed on its trunk goes into the wood instead of dropping to the ground

**In play:** you hit a cicada on a trunk. Its body slides into the tree and is gone from sight, or (a trunk one block
thick) comes out behind it; killed by something that does not push it, it lies on its back in the air at the bark, its half
in the wood. It never drops at the foot of the tree in front of you, as the code means it to.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:424-428` (`die`), `:103` (`CLING`),
`:405-408` (`travel`); its box in `savanna/src/main/java/com/antcolonies/savanna/registry/SavannaEntities.java:530`
**Proof:** (1) It sits with its middle 0.01 off the bark and its box is 0.30 wide, so 0.14 of the box is in the trunk.
(2) `die` turns collision and gravity on where it is ("it drops where it died"). (3) Minecraft's collision
(`VoxelShape.collideX`) never stops a box by a block it is already inside, only by the next one. So sideways it moves freely
into the trunk, and down it is stopped by the top of the trunk block below. (4) A hit pushes it: `LivingEntity.hurt` gives
0.4 away from the attacker before it dies, and a player hitting it stands in front of the bark, so the push is into the
wood. (5) `CicadaRenderer` draws a dead one flat, as on the ground, for its death clip and a second more.
Every kill on bark goes this way; one killed in flight drops rightly.
**Tried to refute:** no knockback resistance, and nothing moves it off the bark first (`fallOff` and `bark.off()` are used
only by the living). Not proven in the game: a trunk whose collision shape is less than a full block may let it slip.
**Fix:** in `die`, when it is on bark, first set it at `bark.off()` (0.4 out, where its flights start) and clear its
sideways speed; then it falls down the front of the trunk. No change to how the game plays.

### 3 (C, proven; perhaps a choice): cicadas settle and sing on a house built of acacia logs

**In play:** in the savanna by day, cicadas come to sit and sing on the log walls or pillars of a player's house, inside
too where a log stands to the top of its column with a free side. The plan says "real bark of living trees only".
**Where:** `savanna/src/main/resources/data/antcolonies/tags/block/cicada_wood.json` (`minecraft:acacia_log`,
`minecraft:acacia_wood`); `savanna/src/main/java/com/antcolonies/savanna/animal/CicadaEntity.java:286-292` (`sapWood`),
`:351-386` (`inColumn`); `savanna/src/main/java/com/antcolonies/savanna/animal/InsectStock.java:80-103`
**Proof:** (1) `InsectStock` tries random columns round each player and asks `inColumn`, which goes down from the top
through air, leaves and listed wood to the first other solid block. (2) `sapWood` asks only for the tag, no char and no dead
limb; nothing asks whether the wood stands in a tree. (3) `onBlock` takes any side of the block with free space. So a log
wall with nothing but logs above it counts as bark.
**Tried to refute:** a plank or slab roof over the logs ends the column's search, so an ordinary roofed room is spared; what
is left is bare log walls, corner posts and pillars. The mod's own trees' wood used in a build does the same.
**Fix:** take the two Minecraft entries off the tag: the mod takes Minecraft's own acacias out of the savanna, so in the
wild nothing changes (an acacia a player grows from a sapling would lose its cicadas). Or leave it, if singers on a log
house are liked.

### 4 (C, likely): armored ground crickets walk into the river after a dead fish on its bed, and are then minutes in the water

**In play:** in the evening or at night at a river bank with half-eaten fish on the shallow bed, an armored cricket leaves
the grass, walks into the water and creeps along the top at about a block in 36 seconds. Over a fish one block down it
"eats", floating above it; over one two blocks down it gives up there and creeps back out.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/ArmoredGroundCricketEntity.java:166-179` (`foodEntity`);
`savanna/src/main/java/com/antcolonies/savanna/animal/PreyInsect.java:785-830` (`FeedGoal.tick`), `:542` (it floats);
`savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverRemainsFeature.java:29-32, 88-104`
**Proof:** (1) `foodEntity` takes any remains with meat within 8 blocks and 2 up or down, before any plant, and never asks
whether they lie in water. (2) New land lays fish remains on the bed in a fifth of the river's chunks (6 in 10 with meat
left), and catfish and crocodiles leave more. (3) Nothing on the small insects forbids water to their routes (Minecraft
only makes it dearer), and `FloatGoal` lets routes cross it: a fish a few blocks out is reached. (4) In water Minecraft
moves an animal by 0.02 times its speed setting (`LivingEntity.travel`), here 0.07, and drops what is carried on from tick
to tick below 0.003 (`aiStep`): 0.0014 blocks a tick. `SlowWalk` puts the lost speed back only on the ground. (5) One block
down, its height over the fish is under 1, so the meal starts at the surface; two down, `cannotGetNearer` gives it up only
once it floats above it. It needs a fish near enough to the bank, so it is seen now and then, not each night.
**Tried to refute:** the plan wants them at "remains at a kill", on land; crabs and the monitor are the fish's eaters. It
should get out again (Minecraft's own hop at the bank; read, not seen in the game), and tries a given-up place once a night only.
**Fix:** in `foodEntity`, leave out remains that lie in water (`!r.isInWater()`). Changes nothing on land.

## Sound

- **The first read's fixes.** R16-1 (a flier saved in the air falls again after a load), R16-7 (killed in flight it drops)
  and R16-8 (no way to a hiding place or away from a danger: it gives up, and tries another) were read through every path.
- **Counts.** The insects' group holds 40 a player's area, the beetle's 4, the dragonfly's 1, the fly clouds' 18, all gone
  past their distance; cicadas and field crickets are topped up to 6 and 8 a player, thrown away past 48 and never saved
  unless named. No path was found that lets any of them run away, or keeps them out for good. No players, another dimension
  and mob spawning turned off are all handled.
- **Cost.** Searches ask whether the land is loaded, stop early and run at most every few ticks; a beetle's route tries a few
  heights and stops; a dragonfly shut in a room tries six ways each 4 ticks, but a closed room is few blocks.
- **Songs.** At most three voices a kind; each ends when its insect hushes, dies, unloads or the world closes.
- **Being cut off.** A rival, caller, spider or remains gone in mid-act ends the act; beetle contests end within 15 s; a
  bush broken drops its cricket; a perch or bark gone is noticed within half a second; the insects' own clocks start again
  harmlessly after a load; night, rain and dawn move each to its rest and back.
- **The crickets' food.** A spider's ball or a carcass eaten up, rotted or hit away while a cricket walks to it: it goes on
  to grass. (In water: finding 4.)
- **Boats.** One can pick up a beetle, locust or cricket, as with any small animal; one flying ends its flight within a few
  ticks and sits.
- **The locust has no life file** (all the others do): it gets the kit's usual numbers (grown, 0.85 to 1.15 of its size, two
  sexes) and one warning line in the log. Nothing to see in play.
- **Sounds.** The four recordings the singers use are listed and there.

## Not reached

- The spider's catch of each insect from the spider's side, and the badger's digging for insects (other readers').
- The flies in the bullfrog's tongue, but for the cloud's own side.
- Clips and models as they look; anything that needs the game running. Finding 2 is worth one look in the game.
- The trees' own collision shapes, block by block.
- How the insects fare in flowing water.
